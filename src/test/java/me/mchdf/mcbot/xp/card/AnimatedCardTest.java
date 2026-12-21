package me.mchdf.mcbot.xp.card;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 움직이는 카드: APNG 풀기, 움직이는 WebP 묶기, 카드 그리기 */
class AnimatedCardTest {

    private static final int RED = 0xFFFF0000, BLUE = 0xFF0000FF, CLEAR = 0;

    // ------------------------------------------------------------------ APNG

    @Test
    void apngFramesAreComposedWithBlendAndDispose() throws IOException {
        // 장면 0: 4×4 빨강 전체 (지우지 않음)
        // 장면 1: (1,1)에 2×2 파랑, 덮어쓰기, 끝나면 그 자리를 지움
        // 장면 2: (0,0)에 2×2 반투명 흰색, 겹치기, 끝나면 앞 장면으로 되돌림
        // 장면 3: (3,3)에 1×1 파랑, 겹치기
        byte[] apng = apng(4, 4,
                new Piece(solid(4, 4, RED), 0, 0, 1, 10, 0, 0),
                new Piece(solid(2, 2, BLUE), 1, 1, 2, 10, 1, 0),
                new Piece(solid(2, 2, 0x80FFFFFF), 0, 0, 0, 0, 2, 1),
                new Piece(solid(1, 1, BLUE), 3, 3, 50, 1000, 0, 1));
        List<Apng.Frame> frames = Apng.decode(apng);
        assertEquals(4, frames.size());
        assertEquals(List.of(100, 200, 100, 50), frames.stream().map(Apng.Frame::delayMs).toList());

        assertEquals(RED, frames.get(0).image().getRGB(1, 1));
        assertEquals(BLUE, frames.get(1).image().getRGB(1, 1));
        assertEquals(RED, frames.get(1).image().getRGB(0, 0));
        // 장면 1이 끝나며 (1,1)~(2,2)가 지워졌고, 그 위에 반투명 흰색이 겹친다.
        assertEquals(CLEAR, frames.get(2).image().getRGB(2, 2));
        assertEquals(0x80, frames.get(2).image().getRGB(1, 1) >>> 24);
        int mixed = frames.get(2).image().getRGB(0, 0);
        assertEquals(0xFF, mixed >>> 24);
        assertTrue((mixed & 0xFF) > 100 && (mixed >> 16 & 0xFF) == 0xFF, Integer.toHexString(mixed));
        // 장면 2는 되돌려지므로 장면 3에서 (0,0)은 다시 빨강, (1,1)은 지워진 채
        assertEquals(RED, frames.get(3).image().getRGB(0, 0));
        assertEquals(CLEAR, frames.get(3).image().getRGB(1, 1));
        assertEquals(BLUE, frames.get(3).image().getRGB(3, 3));
    }

    @Test
    void plainPngIsOneFrameAndBrokenDataIsRejected() throws IOException {
        List<Apng.Frame> frames = Apng.decode(png(solid(3, 2, BLUE)));
        assertEquals(1, frames.size());
        assertEquals(BLUE, frames.get(0).image().getRGB(2, 1));

        assertThrows(IOException.class, () -> Apng.decode("not a png".getBytes(StandardCharsets.ISO_8859_1)));
        assertThrows(IOException.class, () -> Apng.decode(new byte[0]));
        // 그림 밖으로 나가는 장면
        assertThrows(IOException.class, () -> Apng.decode(apng(4, 4, new Piece(solid(2, 2, RED), 3, 3, 1, 10, 0, 0))));
    }

    // ------------------------------------------------------------------ WebP

    @Test
    void animatedWebpHoldsFullFirstFrameThenOnlyTheChangingArea() {
        List<BufferedImage> frames = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            BufferedImage frame = solid(64, 48, 0xFF203040);
            // 장면 2는 장면 1과 같다 → 한 장면으로 합쳐진다.
            int step = i == 2 ? 1 : i;
            Graphics2D g = frame.createGraphics();
            g.setColor(new Color(255, 80 * step, 0));
            g.fillRect(21, 11, 10, 6);
            g.dispose();
            frames.add(frame);
        }
        byte[] webp = AnimatedWebp.encode(frames, new int[]{80, 80, 80, 120});
        assertNotNull(webp);
        assertEquals("RIFF", text(webp, 0));
        assertEquals("WEBP", text(webp, 8));
        assertEquals(webp.length - 8, int32(webp, 4));
        assertEquals("VP8X", text(webp, 12));
        assertEquals(0x12, webp[20] & 0xFF, "움직임 + 투명도");
        assertEquals(63, int24(webp, 24));
        assertEquals(47, int24(webp, 27));

        // ANMF: x/2, y/2, 너비-1, 높이-1, 시간
        List<int[]> anmf = new ArrayList<>();
        for (int offset = 12; offset + 8 <= webp.length; ) {
            int length = int32(webp, offset + 4);
            if (text(webp, offset).equals("ANMF")) {
                anmf.add(new int[]{int24(webp, offset + 8) * 2, int24(webp, offset + 11) * 2, int24(webp, offset + 14) + 1,
                        int24(webp, offset + 17) + 1, int24(webp, offset + 20), webp[offset + 23] & 0xFF});
            }
            offset += 8 + length + (length & 1);
        }
        assertEquals(3, anmf.size());
        assertEquals(List.of(0, 0, 64, 48, 80, 2), toList(anmf.get(0)));
        // 바뀌는 곳은 (21,11)~(30,16). 왼쪽 위는 짝수로 내린다.
        assertEquals(List.of(20, 10, 11, 7, 160, 2), toList(anmf.get(1)));
        assertEquals(List.of(20, 10, 11, 7, 120, 2), toList(anmf.get(2)));
    }

    @Test
    void nothingToAnimateMeansNoWebp() {
        BufferedImage same = solid(16, 16, RED);
        assertNull(AnimatedWebp.encode(List.of(same, same), new int[]{80, 80}));
        assertNull(AnimatedWebp.encode(List.of(same), new int[]{80}));
    }

    // ------------------------------------------------------------------ 카드

    @Test
    void cardIsAnimatedOnlyWhenTheDecorationMoves() {
        CardTheme theme = CardTheme.PROFILE;
        CardData base = new CardData("하늘고래", "skywhale", 24, 1240, 2000, 3, theme.accent(0), null, null, null, 5);
        ProfileDecor still = new ProfileDecor(solid(140, 140, 0x8012B886), null, null);
        assertNull(XPCardRenderer.animatedWebp(theme, base));
        assertNull(XPCardRenderer.animatedWebp(theme, base.withDecor(still)));

        ProfileDecor.Animation animation = new ProfileDecor.Animation(
                List.of(solid(140, 140, 0x8012B886), solid(140, 140, 0x80E8590C), solid(140, 140, 0x8012B886)), new int[]{80, 80, 80});
        ProfileDecor moving = new ProfileDecor(solid(140, 140, 0x8012B886), null, null, animation, null);
        // 다른 테마는 장식을 그리지 않으므로 움직일 것이 없다.
        assertNull(XPCardRenderer.animatedWebp(CardTheme.DARK, base.withDecor(moving)));

        byte[] webp = XPCardRenderer.animatedWebp(theme, base.withDecor(moving));
        assertNotNull(webp);
        assertEquals(CardDraw.WIDTH - 1, int24(webp, 24));
        assertEquals(CardDraw.HEIGHT - 1, int24(webp, 27));
        // 정지 카드는 정지 그림(avatarDecoration)을, 움직이는 카드의 장면은 그 장면의 그림을 쓴다.
        assertEquals(animation.frames().get(1), moving.at(80).avatarDecoration());
        assertEquals(animation.frames().get(0), moving.at(240).avatarDecoration(), "한 바퀴 돌면 처음 장면");
        assertEquals(still.avatarDecoration().getRGB(0, 0), moving.avatarDecoration().getRGB(0, 0));
    }

    @Test
    void nameplateAndDecorationFollowTheLongerTimeline() {
        CardTheme theme = CardTheme.PROFILE;
        CardData base = new CardData("하늘고래", "skywhale", 24, 1240, 2000, 3, theme.accent(0), null, null, null, 5);
        // 이름표: 3장면 × 100ms (300ms), 장식: 2장면 × 100ms (200ms) → 이름표의 시간을 따른다.
        ProfileDecor.Animation plate = new ProfileDecor.Animation(
                List.of(solid(448, 84, 0xFFE8590C), solid(448, 84, 0xFF12B886), solid(448, 84, 0xFF4C6EF5)), new int[]{100, 100, 100});
        ProfileDecor.Animation ring = new ProfileDecor.Animation(
                List.of(solid(140, 140, 0x8012B886), solid(140, 140, 0x80E8590C)), new int[]{100, 100});
        ProfileDecor decor = new ProfileDecor(ring.frames().get(0), plate.frames().get(0), null, ring, plate);
        assertEquals(300, plate.totalMs());
        assertEquals(plate.frames().get(2), decor.at(200).nameplate());
        assertEquals(ring.frames().get(0), decor.at(200).avatarDecoration(), "짧은 쪽은 다시 처음부터");

        byte[] webp = XPCardRenderer.animatedWebp(theme, base.withDecor(decor));
        assertNotNull(webp);
        int frames = 0;
        for (int offset = 12; offset + 8 <= webp.length; ) {
            int length = int32(webp, offset + 4);
            frames += text(webp, offset).equals("ANMF") ? 1 : 0;
            offset += 8 + length + (length & 1);
        }
        assertEquals(3, frames);

        // 이름표만 움직여도 움직이는 카드가 된다.
        assertNotNull(XPCardRenderer.animatedWebp(theme, base.withDecor(new ProfileDecor(null, plate.frames().get(0), null, null, plate))));
    }

    // ------------------------------------------------------------------ 도구

    private record Piece(BufferedImage image, int x, int y, int delayNumerator, int delayDenominator, int dispose, int blend) {
    }

    private static BufferedImage solid(int width, int height, int argb) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                image.setRGB(x, y, argb);
            }
        }
        return image;
    }

    private static byte[] png(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    /** 조각들로 APNG를 만든다. 첫 조각은 IDAT, 나머지는 fdAT로 넣는다. */
    private static byte[] apng(int width, int height, Piece... pieces) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] first = png(solid(width, height, CLEAR));
        out.write(first, 0, 8);
        out.write(first, 8, 25); // IHDR (8비트 RGBA)
        chunk(out, "acTL", ByteBuffer.allocate(8).putInt(pieces.length).putInt(0).array());
        int sequence = 0;
        for (int i = 0; i < pieces.length; i++) {
            Piece piece = pieces[i];
            chunk(out, "fcTL", ByteBuffer.allocate(26).putInt(sequence++)
                    .putInt(piece.image.getWidth()).putInt(piece.image.getHeight()).putInt(piece.x).putInt(piece.y)
                    .putShort((short) piece.delayNumerator).putShort((short) piece.delayDenominator)
                    .put((byte) piece.dispose).put((byte) piece.blend).array());
            for (byte[] data : idat(png(piece.image))) {
                if (i == 0) {
                    chunk(out, "IDAT", data);
                } else {
                    chunk(out, "fdAT", ByteBuffer.allocate(4 + data.length).putInt(sequence++).put(data).array());
                }
            }
        }
        chunk(out, "IEND", new byte[0]);
        return out.toByteArray();
    }

    private static List<byte[]> idat(byte[] png) {
        List<byte[]> result = new ArrayList<>();
        for (int offset = 8; offset + 12 <= png.length; ) {
            int length = ByteBuffer.wrap(png, offset, 4).getInt();
            if (new String(png, offset + 4, 4, StandardCharsets.ISO_8859_1).equals("IDAT")) {
                result.add(java.util.Arrays.copyOfRange(png, offset + 8, offset + 8 + length));
            }
            offset += 12 + length;
        }
        return result;
    }

    private static void chunk(ByteArrayOutputStream out, String type, byte[] data) throws IOException {
        byte[] name = type.getBytes(StandardCharsets.ISO_8859_1);
        CRC32 crc = new CRC32();
        crc.update(name);
        crc.update(data);
        out.write(ByteBuffer.allocate(4).putInt(data.length).array());
        out.write(name);
        out.write(data);
        out.write(ByteBuffer.allocate(4).putInt((int) crc.getValue()).array());
    }

    private static String text(byte[] data, int offset) {
        return new String(data, offset, 4, StandardCharsets.ISO_8859_1);
    }

    private static int int24(byte[] data, int offset) {
        return (data[offset] & 0xFF) | (data[offset + 1] & 0xFF) << 8 | (data[offset + 2] & 0xFF) << 16;
    }

    private static int int32(byte[] data, int offset) {
        return int24(data, offset) | (data[offset + 3] & 0xFF) << 24;
    }

    private static List<Integer> toList(int[] values) {
        return java.util.Arrays.stream(values).boxed().toList();
    }
}
