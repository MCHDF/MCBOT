package me.mchdf.mcbot.xp.card;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

/**
 * 장면들을 움직이는 WebP 한 파일로 묶습니다. GIF와 달리 색이 256개로 줄지 않고 반투명도 그대로 남습니다.
 * <p>
 * 장면 하나하나는 WebP ImageIO 플러그인(libwebp)이 압축하고, 여기서는 그 결과를 움직이는 WebP의 틀
 * ({@code VP8X} · {@code ANIM} · {@code ANMF})에 넣습니다. 첫 장면은 카드 전체를, 그 뒤 장면은 바뀌는 부분만 담습니다.
 */
public final class AnimatedWebp {

    private static final Logger LOGGER = LoggerFactory.getLogger(AnimatedWebp.class);
    private static final float QUALITY = 0.9f;

    private AnimatedWebp() {
    }

    /**
     * @param frames   같은 크기의 장면들 (2개 이상)
     * @param delaysMs 장면마다 보여 주는 시간
     * @return 움직이는 WebP. 압축기를 쓸 수 없거나 움직이는 부분이 없으면 null
     */
    public static @Nullable byte[] encode(List<BufferedImage> frames, int[] delaysMs) {
        if (frames.size() < 2 || frames.size() != delaysMs.length) {
            return null;
        }
        try {
            int width = frames.get(0).getWidth();
            int height = frames.get(0).getHeight();
            int[][] pixels = new int[frames.size()][];
            for (int i = 0; i < pixels.length; i++) {
                BufferedImage frame = frames.get(i);
                if (frame.getWidth() != width || frame.getHeight() != height) {
                    throw new IOException("장면 크기가 서로 다름");
                }
                pixels[i] = frame.getRGB(0, 0, width, height, null, 0, width);
            }
            Rectangle changing = changing(pixels, width, height);
            if (changing == null) {
                return null;
            }

            ByteArrayOutputStream body = new ByteArrayOutputStream();
            // VP8X: 움직임(0x02) + 투명도(0x10), 캔버스 크기
            ByteArrayOutputStream vp8x = new ByteArrayOutputStream();
            vp8x.write(0x02 | 0x10);
            vp8x.write(new byte[3]);
            uint24(vp8x, width - 1);
            uint24(vp8x, height - 1);
            chunk(body, "VP8X", vp8x.toByteArray());
            // ANIM: 배경색(쓰이지 않음) + 반복 횟수(0 = 끝없이)
            chunk(body, "ANIM", new byte[6]);

            int previous = -1;
            int pendingDelay = 0;
            byte[] pendingFrame = null;
            Rectangle pendingArea = null;
            for (int i = 0; i < pixels.length; i++) {
                Rectangle area = i == 0 ? new Rectangle(0, 0, width, height) : changing;
                // 앞 장면과 바뀌는 부분이 똑같으면 새 장면을 넣지 않고 앞 장면을 더 오래 보여 준다.
                if (previous >= 0 && same(pixels[previous], pixels[i], width, changing)) {
                    pendingDelay += Math.max(1, delaysMs[i]);
                    continue;
                }
                if (pendingFrame != null) {
                    frame(body, pendingFrame, pendingArea, pendingDelay);
                }
                pendingFrame = still(frames.get(i).getSubimage(area.x, area.y, area.width, area.height));
                pendingArea = area;
                pendingDelay = Math.max(1, delaysMs[i]);
                previous = i;
            }
            frame(body, pendingFrame, pendingArea, pendingDelay);

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            out.write("RIFF".getBytes(StandardCharsets.ISO_8859_1));
            uint32(out, body.size() + 4);
            out.write("WEBP".getBytes(StandardCharsets.ISO_8859_1));
            body.writeTo(out);
            return out.toByteArray();
        } catch (IOException | RuntimeException | LinkageError e) {
            // 압축기(네이티브 라이브러리)를 못 쓰는 서버에서는 정지 그림으로 대신한다.
            LOGGER.warn("움직이는 WebP를 만들지 못함: {}", e.toString());
            return null;
        }
    }

    /** 장면들 사이에 달라지는 픽셀을 모두 감싸는 사각형 (왼쪽 위 좌표는 짝수). 달라지는 곳이 없으면 null */
    private static @Nullable Rectangle changing(int[][] pixels, int width, int height) {
        int left = width, top = height, right = -1, bottom = -1;
        int[] first = pixels[0];
        for (int f = 1; f < pixels.length; f++) {
            int[] other = pixels[f];
            for (int y = 0; y < height; y++) {
                int row = y * width;
                if (Arrays.mismatch(first, row, row + width, other, row, row + width) < 0) {
                    continue;
                }
                top = Math.min(top, y);
                bottom = Math.max(bottom, y);
                for (int x = 0; x < left; x++) {
                    if (first[row + x] != other[row + x]) {
                        left = x;
                        break;
                    }
                }
                for (int x = width - 1; x > right; x--) {
                    if (first[row + x] != other[row + x]) {
                        right = x;
                        break;
                    }
                }
            }
        }
        if (right < 0) {
            return null;
        }
        // 장면 위치는 2픽셀 단위로만 적을 수 있다.
        left -= left % 2;
        top -= top % 2;
        return new Rectangle(left, top, right - left + 1, bottom - top + 1);
    }

    private static boolean same(int[] a, int[] b, int width, Rectangle area) {
        for (int y = area.y; y < area.y + area.height; y++) {
            int from = y * width + area.x;
            if (Arrays.mismatch(a, from, from + area.width, b, from, from + area.width) >= 0) {
                return false;
            }
        }
        return true;
    }

    /** ANMF: 위치 · 크기 · 시간과 그림. 앞 장면 위에 섞지 않고 그대로 덮어쓴다 (반투명 픽셀이 겹쳐 진해지지 않도록). */
    private static void frame(ByteArrayOutputStream body, byte[] image, Rectangle area, int delayMs) throws IOException {
        ByteArrayOutputStream anmf = new ByteArrayOutputStream();
        uint24(anmf, area.x / 2);
        uint24(anmf, area.y / 2);
        uint24(anmf, area.width - 1);
        uint24(anmf, area.height - 1);
        uint24(anmf, Math.min(delayMs, 0xFFFFFF));
        anmf.write(0x02);
        anmf.write(image);
        chunk(body, "ANMF", anmf.toByteArray());
    }

    /** 그림 한 장을 WebP로 압축하고, 그림 조각({@code ALPH} · {@code VP8 } · {@code VP8L})만 꺼냅니다. */
    private static byte[] still(BufferedImage image) throws IOException {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByMIMEType("image/webp");
        if (!writers.hasNext()) {
            throw new IOException("WebP 압축기가 없음");
        }
        ImageWriter writer = writers.next();
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        try (MemoryCacheImageOutputStream stream = new MemoryCacheImageOutputStream(file)) {
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionType("Lossy");
            param.setCompressionQuality(QUALITY);
            writer.setOutput(stream);
            // getSubimage로 잘라낸 그림은 압축기가 원본 전체를 읽을 수 있어 새 그림으로 옮겨 준다.
            BufferedImage copy = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
            copy.setRGB(0, 0, image.getWidth(), image.getHeight(),
                    image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth()), 0, image.getWidth());
            writer.write(null, new IIOImage(copy, null, null), param);
        } finally {
            writer.dispose();
        }

        byte[] riff = file.toByteArray();
        if (riff.length < 12 || riff[0] != 'R' || riff[8] != 'W') {
            throw new IOException("WebP 압축 결과를 읽을 수 없음");
        }
        ByteArrayOutputStream chunks = new ByteArrayOutputStream();
        List<String> kept = new ArrayList<>();
        int offset = 12;
        while (offset + 8 <= riff.length) {
            String type = new String(riff, offset, 4, StandardCharsets.ISO_8859_1);
            int length = (riff[offset + 4] & 0xFF) | (riff[offset + 5] & 0xFF) << 8
                    | (riff[offset + 6] & 0xFF) << 16 | (riff[offset + 7] & 0xFF) << 24;
            int padded = length + (length & 1);
            if (length < 0 || offset + 8L + length > riff.length) {
                throw new IOException("WebP 조각 길이가 잘못됨");
            }
            if (type.equals("ALPH") || type.equals("VP8 ") || type.equals("VP8L")) {
                chunks.write(riff, offset, Math.min(8 + padded, riff.length - offset));
                if (offset + 8 + padded > riff.length) {
                    chunks.write(0);
                }
                kept.add(type);
            }
            offset += 8 + padded;
        }
        if (!kept.contains("VP8 ") && !kept.contains("VP8L")) {
            throw new IOException("WebP 압축 결과에 그림이 없음");
        }
        return chunks.toByteArray();
    }

    private static void chunk(ByteArrayOutputStream out, String type, byte[] data) throws IOException {
        out.write(type.getBytes(StandardCharsets.ISO_8859_1));
        uint32(out, data.length);
        out.write(data);
        if ((data.length & 1) == 1) {
            out.write(0);
        }
    }

    private static void uint24(ByteArrayOutputStream out, int value) {
        out.write(value & 0xFF);
        out.write((value >> 8) & 0xFF);
        out.write((value >> 16) & 0xFF);
    }

    private static void uint32(ByteArrayOutputStream out, int value) {
        uint24(out, value);
        out.write((value >> 24) & 0xFF);
    }
}
