package me.mchdf.mcbot.xp.card;

import me.mchdf.mcbot.xp.card.ProfileDecor.NameStyle;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 이름 효과: 효과마다 다른 모습, 움직임, 움직이는 카드의 장면 나누기 */
class NameEffectTest {

    private static final CardTheme THEME = CardTheme.PROFILE;
    private static final List<Color> COLORS = List.of(new Color(0x7E4FCB), new Color(0x67CB98));
    private static final CardData BASE = new CardData("MCHDF 고래", "mchdf", 6, 1563, 1800, 7, THEME.accent(0), null, null, null, 0);

    @Test
    void everyEffectLooksDifferent() {
        int[][] cards = new int[9][];
        for (int effect = 1; effect <= 8; effect++) {
            cards[effect] = pixels(card(effect, 0, 0));
            for (int earlier = 1; earlier < effect; earlier++) {
                assertTrue(difference(cards[earlier], cards[effect]) > 50, "효과 " + earlier + " · " + effect + "가 같게 보임");
            }
        }
        // 모르는 효과 번호는 단색으로 그린다.
        assertArrayEquals(cards[1], pixels(card(99, 0, 0)));
    }

    @Test
    void stillCardShowsTheRestingLook() {
        // 정지 카드는 움직이기 전 모습이고, 움직이는 카드의 첫 장면과 같다.
        for (int effect = 1; effect <= 8; effect++) {
            assertArrayEquals(pixels(card(effect, 0, 0)), pixels(card(effect, 0, 4000)), "효과 " + effect);
        }
    }

    @Test
    void onlyMovingEffectsChangeOverTime() {
        for (int effect = 1; effect <= 8; effect++) {
            boolean moves = new NameStyle(10, effect, COLORS).isAnimated();
            assertEquals(effect == 3 || effect == 4 || effect == 5 || effect == 7 || effect == 8, moves, "효과 " + effect);
            // 650ms: 네온이 깜빡이고, 툰 · 프리즘은 흐르고, 팝 · 구미는 글자가 움직이는 시점
            int changed = difference(pixels(card(effect, 0, 4000)), pixels(card(effect, 650, 4000)));
            assertEquals(moves, changed > 20, "효과 " + effect + ": 달라진 픽셀 " + changed);
        }
        // 움직임은 앞쪽 절반에서 끝나고(프리즘 제외) 한 바퀴 돌면 처음으로 돌아온다.
        // 팝은 Discord 정의대로 받침의 밝은 띠가 끝 위치에 머물러 처음과 조금 다르므로 빼고 본다.
        for (int effect : new int[]{3, 4, 8}) {
            assertArrayEquals(pixels(card(effect, 0, 4000)), pixels(card(effect, 3000, 4000)), "효과 " + effect);
        }
        assertArrayEquals(pixels(card(7, 0, 4000)), pixels(card(7, 2000, 4000)), "프리즘은 2초에 한 바퀴");
    }

    @Test
    void effectsWithOneColorOrNoneFallBack() {
        // 색이 없으면 효과 없이 기본 글자색, 색이 하나뿐인 프리즘은 단색이라 움직이지 않는다.
        assertFalse(new NameStyle(10, 3, List.of()).isAnimated());
        assertFalse(new NameStyle(10, 7, List.of(Color.RED)).isAnimated());
        assertTrue(new NameStyle(10, 8, List.of(Color.RED)).isAnimated());
        BufferedImage plain = XPCardRenderer.card(THEME, BASE.withDecor(new ProfileDecor(null, null, new NameStyle(10, 3, List.of()))));
        BufferedImage white = XPCardRenderer.card(THEME, BASE.withDecor(new ProfileDecor(null, null, new NameStyle(10, 1, List.of()))));
        assertArrayEquals(pixels(white), pixels(plain));
        // 빈 이름도 그릴 수 있어야 한다.
        CardData blank = new CardData(" ", "mchdf", 6, 1563, 1800, 7, THEME.accent(0), null, null, null, 0);
        for (int effect = 1; effect <= 8; effect++) {
            assertNotNull(XPCardRenderer.card(THEME, blank.withDecor(new ProfileDecor(null, null, new NameStyle(11, effect, COLORS)))));
        }
    }

    @Test
    void movingNameMakesAnAnimatedCard() {
        assertNull(XPCardRenderer.animatedWebp(THEME, BASE.withDecor(new ProfileDecor(null, null, new NameStyle(10, 2, COLORS)))));
        assertNull(XPCardRenderer.animatedWebp(CardTheme.DARK, BASE.withDecor(new ProfileDecor(null, null, new NameStyle(10, 5, COLORS)))));
        byte[] webp = XPCardRenderer.animatedWebp(THEME, BASE.withDecor(new ProfileDecor(null, null, new NameStyle(10, 5, COLORS))));
        assertNotNull(webp);
        assertEquals(NameEffect.LOOP_MS, totalMs(webp));
    }

    @Test
    void cardLoopFollowsTheDecoration() {
        // 장식이 없으면 이름 효과의 길이 그대로, 있으면 장식 길이의 정수배 중 4초에 가장 가까운 값
        assertEquals(4000, XPCardRenderer.nameLoopMs(0));
        assertEquals(4980, XPCardRenderer.nameLoopMs(4980));
        assertEquals(4000, XPCardRenderer.nameLoopMs(1000));
        assertEquals(5000, XPCardRenderer.nameLoopMs(2500));
        assertEquals(9000, XPCardRenderer.nameLoopMs(9000));

        assertEquals(80, XPCardRenderer.even(4000).length);
        int[] uneven = XPCardRenderer.even(4980);
        assertEquals(4980, sum(uneven));
        assertEquals(50, uneven[0]);
        // 아주 긴 장식은 장면 수가 넘치지 않게 간격을 늘린다.
        int[] slow = XPCardRenderer.even(9000);
        assertEquals(100, slow.length);
        assertEquals(9000, sum(slow));

        // 장식(300ms)과 이름 효과가 함께 움직이면 카드는 장식 길이의 정수배로 돈다.
        ProfileDecor.Animation ring = new ProfileDecor.Animation(
                List.of(solid(0x8012B886), solid(0x80E8590C), solid(0x804C6EF5)), new int[]{100, 100, 100});
        byte[] webp = XPCardRenderer.animatedWebp(THEME,
                BASE.withDecor(new ProfileDecor(ring.frames().get(0), null, new NameStyle(10, 3, COLORS), ring, null)));
        assertNotNull(webp);
        assertEquals(3900, totalMs(webp));
    }

    // ------------------------------------------------------------------ 도구

    private static BufferedImage card(int effect, int timeMs, int loopMs) {
        ProfileDecor decor = new ProfileDecor(null, null, new NameStyle(10, effect, COLORS));
        return XPCardRenderer.card(THEME, BASE.withDecor(decor.at(timeMs, loopMs)));
    }

    private static int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    private static int difference(int[] a, int[] b) {
        int count = 0;
        for (int i = 0; i < a.length; i++) {
            count += a[i] == b[i] ? 0 : 1;
        }
        return count;
    }

    private static BufferedImage solid(int argb) {
        BufferedImage image = new BufferedImage(140, 140, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 140; y++) {
            for (int x = 0; x < 140; x++) {
                image.setRGB(x, y, argb);
            }
        }
        return image;
    }

    private static int sum(int[] values) {
        int total = 0;
        for (int value : values) {
            total += value;
        }
        return total;
    }

    /** 움직이는 WebP의 장면 시간을 모두 더한 값 (ANMF 조각의 24비트 시간) */
    private static int totalMs(byte[] webp) {
        int total = 0;
        for (int offset = 12; offset + 8 <= webp.length; ) {
            int length = (webp[offset + 4] & 0xFF) | (webp[offset + 5] & 0xFF) << 8 | (webp[offset + 6] & 0xFF) << 16 | (webp[offset + 7] & 0xFF) << 24;
            if (new String(webp, offset, 4, java.nio.charset.StandardCharsets.US_ASCII).equals("ANMF")) {
                total += (webp[offset + 20] & 0xFF) | (webp[offset + 21] & 0xFF) << 8 | (webp[offset + 22] & 0xFF) << 16;
            }
            offset += 8 + length + (length & 1);
        }
        return total;
    }
}
