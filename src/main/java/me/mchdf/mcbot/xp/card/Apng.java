package me.mchdf.mcbot.xp.card;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.CRC32;

/**
 * 움직이는 PNG(APNG)를 장면별 그림으로 풉니다. Discord의 아바타 장식이 이 형식입니다.
 * <p>
 * {@code ImageIO}는 APNG의 첫 그림만 읽으므로, 장면마다 조각({@code fdAT})을 보통 PNG로 다시 묶어 읽은 뒤
 * APNG 규칙(덮어쓰기 · 겹치기, 장면 뒤 지우기 · 되돌리기)대로 합칩니다.
 */
public final class Apng {

    /** 너무 크거나 긴 그림은 풀지 않는다 (메모리 보호). */
    private static final int MAX_SIDE = 1024;
    private static final int MAX_FRAMES = 120;

    private static final byte[] SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

    /**
     * @param image   합쳐진 장면 (그림 전체 크기, 투명 배경)
     * @param delayMs 이 장면을 보여 주는 시간
     */
    public record Frame(BufferedImage image, int delayMs) {
    }

    private record Chunk(String type, byte[] data) {
    }

    /** 장면 하나의 머리({@code fcTL})와 그 조각들 */
    private static final class Raw {
        int width, height, x, y, delayMs, dispose, blend;
        final List<byte[]> data = new ArrayList<>();
    }

    private Apng() {
    }

    /**
     * @return 장면들. 움직이지 않는 PNG이면 장면 하나
     * @throws IOException PNG가 아니거나 읽을 수 없는 경우, 너무 큰 경우
     */
    public static List<Frame> decode(byte[] png) throws IOException {
        List<Chunk> chunks = chunks(png);
        if (chunks.isEmpty() || !chunks.get(0).type.equals("IHDR") || chunks.get(0).data.length != 13) {
            throw new IOException("PNG 머리(IHDR)가 없음");
        }
        byte[] header = chunks.get(0).data;
        int width = ByteBuffer.wrap(header, 0, 4).getInt();
        int height = ByteBuffer.wrap(header, 4, 4).getInt();
        if (width <= 0 || height <= 0 || width > MAX_SIDE || height > MAX_SIDE) {
            throw new IOException("PNG 크기가 범위를 벗어남: " + width + "x" + height);
        }

        // IDAT 앞의 나머지 조각(팔레트 · 투명도 등)은 모든 장면이 함께 쓴다.
        List<Chunk> shared = new ArrayList<>();
        List<Raw> raws = new ArrayList<>();
        Raw current = null;
        boolean animated = false;
        boolean sawData = false;
        for (Chunk chunk : chunks.subList(1, chunks.size())) {
            switch (chunk.type) {
                case "acTL" -> animated = true;
                case "fcTL" -> {
                    if (chunk.data.length < 26) {
                        throw new IOException("fcTL이 짧음");
                    }
                    if (raws.size() >= MAX_FRAMES) {
                        throw new IOException("장면이 너무 많음");
                    }
                    ByteBuffer in = ByteBuffer.wrap(chunk.data);
                    current = new Raw();
                    in.getInt();
                    current.width = in.getInt();
                    current.height = in.getInt();
                    current.x = in.getInt();
                    current.y = in.getInt();
                    int numerator = in.getShort() & 0xFFFF;
                    int denominator = in.getShort() & 0xFFFF;
                    current.delayMs = Math.round(numerator * 1000f / (denominator == 0 ? 100 : denominator));
                    current.dispose = in.get();
                    current.blend = in.get();
                    if (current.width <= 0 || current.height <= 0 || current.x < 0 || current.y < 0
                            || current.x + (long) current.width > width || current.y + (long) current.height > height) {
                        throw new IOException("장면이 그림 밖으로 나감");
                    }
                    raws.add(current);
                }
                case "IDAT" -> {
                    sawData = true;
                    // fcTL보다 먼저 나온 IDAT는 움직임에 들어가지 않는 기본 그림이다.
                    if (current != null) {
                        current.data.add(chunk.data);
                    }
                }
                case "fdAT" -> {
                    if (current != null && chunk.data.length > 4) {
                        current.data.add(java.util.Arrays.copyOfRange(chunk.data, 4, chunk.data.length));
                    }
                }
                case "IEND" -> {
                }
                default -> {
                    if (!sawData) {
                        shared.add(chunk);
                    }
                }
            }
        }
        raws.removeIf(raw -> raw.data.isEmpty());
        if (!animated || raws.isEmpty()) {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
            if (image == null) {
                throw new IOException("PNG를 읽을 수 없음");
            }
            return List.of(new Frame(argb(image), 0));
        }

        List<Frame> frames = new ArrayList<>();
        BufferedImage canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < raws.size(); i++) {
            Raw raw = raws.get(i);
            BufferedImage piece = ImageIO.read(new ByteArrayInputStream(png(header, raw, shared)));
            if (piece == null) {
                throw new IOException("장면 " + i + "을 읽을 수 없음");
            }
            // 첫 장면에서 "되돌리기"는 "지우기"와 같다.
            int dispose = raw.dispose == 2 && i == 0 ? 1 : raw.dispose;
            BufferedImage before = dispose == 2 ? copy(canvas) : null;

            Graphics2D g = canvas.createGraphics();
            g.setComposite(raw.blend == 0 ? AlphaComposite.Src : AlphaComposite.SrcOver);
            g.drawImage(argb(piece), raw.x, raw.y, null);
            g.dispose();
            // 0ms는 "가능한 한 빨리"라는 뜻이라 브라우저처럼 100ms로 본다.
            frames.add(new Frame(copy(canvas), raw.delayMs <= 10 ? 100 : raw.delayMs));

            if (dispose == 1) {
                Graphics2D clear = canvas.createGraphics();
                clear.setComposite(AlphaComposite.Clear);
                clear.fillRect(raw.x, raw.y, raw.width, raw.height);
                clear.dispose();
            } else if (before != null) {
                canvas = before;
            }
        }
        return frames;
    }

    private static List<Chunk> chunks(byte[] png) throws IOException {
        if (png.length < SIGNATURE.length || !java.util.Arrays.equals(png, 0, SIGNATURE.length, SIGNATURE, 0, SIGNATURE.length)) {
            throw new IOException("PNG가 아님");
        }
        List<Chunk> chunks = new ArrayList<>();
        int offset = SIGNATURE.length;
        while (offset + 12 <= png.length) {
            int length = ByteBuffer.wrap(png, offset, 4).getInt();
            if (length < 0 || offset + 12L + length > png.length) {
                throw new IOException("PNG 조각 길이가 잘못됨");
            }
            String type = new String(png, offset + 4, 4, StandardCharsets.ISO_8859_1);
            chunks.add(new Chunk(type, java.util.Arrays.copyOfRange(png, offset + 8, offset + 8 + length)));
            offset += 12 + length;
            if (type.equals("IEND")) {
                break;
            }
        }
        return chunks;
    }

    /** 장면 하나를 혼자서 읽을 수 있는 PNG로 묶습니다 (크기만 장면 것으로 바꾼 머리 + 공용 조각 + 그림 조각). */
    private static byte[] png(byte[] header, Raw raw, List<Chunk> shared) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(SIGNATURE);
        byte[] ihdr = header.clone();
        ByteBuffer.wrap(ihdr).putInt(raw.width).putInt(raw.height);
        write(out, "IHDR", ihdr);
        for (Chunk chunk : shared) {
            write(out, chunk.type, chunk.data);
        }
        for (byte[] data : raw.data) {
            write(out, "IDAT", data);
        }
        write(out, "IEND", new byte[0]);
        return out.toByteArray();
    }

    private static void write(ByteArrayOutputStream out, String type, byte[] data) throws IOException {
        byte[] name = type.getBytes(StandardCharsets.ISO_8859_1);
        CRC32 crc = new CRC32();
        crc.update(name);
        crc.update(data);
        out.write(ByteBuffer.allocate(4).putInt(data.length).array());
        out.write(name);
        out.write(data);
        out.write(ByteBuffer.allocate(4).putInt((int) crc.getValue()).array());
    }

    private static BufferedImage argb(BufferedImage image) {
        if (image.getType() == BufferedImage.TYPE_INT_ARGB) {
            return image;
        }
        return copy(image);
    }

    private static BufferedImage copy(BufferedImage image) {
        BufferedImage result = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = result.createGraphics();
        g.setComposite(AlphaComposite.Src);
        g.drawImage(image, 0, 0, null);
        g.dispose();
        return result;
    }
}
