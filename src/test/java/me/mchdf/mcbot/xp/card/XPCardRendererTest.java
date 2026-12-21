package me.mchdf.mcbot.xp.card;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 모든 테마가 여러 입력(긴 이름, 큰 숫자, 빈 값)에서 오류 없이 그려지는지 확인합니다.
 * <p>
 * 눈으로 확인하려면 환경 변수 {@code CARD_PREVIEW_DIR}에 폴더를 지정하고 테스트를 돌리면
 * 그 폴더에 PNG가 저장됩니다.
 */
class XPCardRendererTest {

    private static final int[] WEEK = {110, 190, 70, 235, 150, 320, 40};

    private static CardData normal(CardTheme theme, int accent) {
        return new CardData("하늘고래", "skywhale", 24, 1240, 2000, 3, theme.accent(accent), null, null, WEEK, 5);
    }

    private static CardData extreme(CardTheme theme) {
        return new CardData("Very Long Display Name 아주아주 긴 이름입니다 끝", "a_very_long_username_32_chars_xx",
                128, 38399, 38400, 1234, theme.accent(1), avatar(), banner(), null, 0);
    }

    private static CardData empty(CardTheme theme) {
        return new CardData("", null, 0, -5, 0, -1, theme.accent(2), avatar(), null, new int[7], 2);
    }

    @Test
    void everyThemeRendersEverySample() throws IOException {
        for (CardTheme theme : CardTheme.values()) {
            List<CardData> samples = new ArrayList<>();
            for (int accent = 0; accent < theme.accentCount(); accent++) {
                samples.add(normal(theme, accent));
            }
            samples.add(extreme(theme));
            samples.add(empty(theme));

            for (int i = 0; i < samples.size(); i++) {
                BufferedImage image = XPCardRenderer.card(theme, samples.get(i));
                assertEquals(CardDraw.WIDTH, image.getWidth(), theme.key);
                assertEquals(CardDraw.HEIGHT, image.getHeight(), theme.key);
                // 카드 한가운데는 항상 불투명하게 칠해져 있어야 한다.
                assertEquals(255, image.getRGB(CardDraw.WIDTH / 2, CardDraw.HEIGHT / 2) >>> 24, theme.key);
                assertTrue(XPCardRenderer.png(image).length > 1000, theme.key);
                save(image, theme.key + "-" + i);
            }
        }
    }

    @Test
    void roundedThemesHaveTransparentCornersAndSquareThemesDoNot() {
        for (CardTheme theme : CardTheme.values()) {
            BufferedImage image = XPCardRenderer.card(theme, normal(theme, 0));
            int cornerAlpha = image.getRGB(0, 0) >>> 24;
            if (theme.radius > 0) {
                assertEquals(0, cornerAlpha, theme.key);
            } else {
                assertEquals(255, cornerAlpha, theme.key);
            }
        }
    }

    @Test
    void scaledCardIsDrawnAtTheScaledSize() {
        BufferedImage image = XPCardRenderer.card(CardTheme.RING, normal(CardTheme.RING, 0), 0.76);
        assertEquals(710, image.getWidth());
        assertEquals(214, image.getHeight());
    }

    @Test
    void themeKeysAreUniqueAndUnknownKeyFallsBackToDefault() {
        long distinct = java.util.Arrays.stream(CardTheme.values()).map(theme -> theme.key).distinct().count();
        assertEquals(CardTheme.values().length, distinct);
        for (CardTheme theme : CardTheme.values()) {
            assertSame(theme, CardTheme.fromKey(theme.key));
            // 버튼 ID(최대 100자)에 들어가므로 짧아야 하고 구분자를 포함하면 안 된다.
            assertTrue(theme.key.matches("[a-z]{1,16}"), theme.key);
            assertEquals(4, theme.accentCount(), theme.key);
        }
        assertSame(CardTheme.DEFAULT, CardTheme.fromKey("no-such-theme"));
        assertSame(CardTheme.DEFAULT, CardTheme.fromKey(null));
    }

    @Test
    void boldDimsTheBannerAndUsesWhiteInkAndOnlyBoldAndProfileUseBanner() {
        for (CardTheme theme : CardTheme.values()) {
            assertEquals(theme == CardTheme.BOLD || theme == CardTheme.PROFILE, theme.usesBanner, theme.key);
            assertEquals(theme == CardTheme.PROFILE, theme.usesProfile, theme.key);
        }
        BufferedImage onLight = XPCardRenderer.card(CardTheme.BOLD, withBanner(solid(0xFFFFFF)));
        BufferedImage onDark = XPCardRenderer.card(CardTheme.BOLD, withBanner(solid(0x101010)));
        BufferedImage noBanner = XPCardRenderer.card(CardTheme.BOLD, normal(CardTheme.BOLD, 0));
        // 배너는 밝기를 60% 낮춰 깐다: 흰색 255 → 102 (글자 · 막대가 없는 자리에서 확인)
        assertEquals(0xFF666666, onLight.getRGB(CardDraw.WIDTH / 2, 150));
        // 이름 글자가 지나가는 줄을 훑어, 가장 밝은/어두운 픽셀로 글자색을 확인한다.
        assertTrue(extremeLuma(onLight, true) > 215, "밝은 배너에서도 흰 글자");
        assertTrue(extremeLuma(onDark, true) > 215, "어두운 배너에서는 흰 글자");
        // 글자 둘레에 후광이 없으므로 배경보다 어두운 픽셀이 없다.
        assertTrue(extremeLuma(onLight, false) >= 102, "후광 없음");
        // 배너가 없으면 강조 색 단색 배경
        assertEquals(CardTheme.BOLD.accent(0).getRGB(), noBanner.getRGB(CardDraw.WIDTH / 2, 150));
    }

    @Test
    void profileUsesBannerAsBackgroundAndPlainBaseWithout() {
        CardData plain = normal(CardTheme.PROFILE, 0);
        BufferedImage noBanner = XPCardRenderer.card(CardTheme.PROFILE, plain);
        BufferedImage onLight = XPCardRenderer.card(CardTheme.PROFILE,
                new CardData("MMMM", "mmmm", 6, 1563, 1800, 7, CardTheme.PROFILE.accent(0), avatar(), solid(0xFFFFFF), null, 5));
        // 이름 줄과 LEVEL 줄 사이의 빈 자리: 배너가 없으면 바탕색, 있으면 밝기를 60% 낮춘 배너 (흰색 255 → 102)
        assertEquals(0xFF101114, noBanner.getRGB(CardDraw.WIDTH / 2, 160));
        assertEquals(0xFF666666, onLight.getRGB(CardDraw.WIDTH / 2, 160));
    }

    @Test
    void profileDrawsDecorAndFillsTheBarWithNameColors() throws IOException {
        Color from = new Color(0x7E4FCB), to = new Color(0x67CB98);
        ProfileDecor decor = new ProfileDecor(decoration(), nameplate(), new ProfileDecor.NameStyle(10, 2, List.of(from, to)));
        CardData base = new CardData("MCHDF 하늘", "mchdf", 6, 1800, 1800, 7, CardTheme.PROFILE.accent(0), avatar(), null, null, 5);
        BufferedImage plain = XPCardRenderer.card(CardTheme.PROFILE, base);
        BufferedImage styled = XPCardRenderer.card(CardTheme.PROFILE, base.withDecor(decor));
        save(styled, "profile-decor");
        save(XPCardRenderer.card(CardTheme.PROFILE, extreme(CardTheme.PROFILE).withDecor(decor)), "profile-decor-extreme");
        save(XPCardRenderer.card(CardTheme.PROFILE, base.withDecor(decor), 0.76), "profile-decor-small");

        // 막대(y 236 ~ 250, x 40 ~ 894)의 양 끝: 스타일이 없으면 강조 색, 있으면 이름 색의 그라데이션
        int barY = CardDraw.HEIGHT - 32 - 7;
        assertEquals(CardTheme.PROFILE.accent(0).getRGB(), plain.getRGB(60, barY));
        assertEquals(CardTheme.PROFILE.accent(0).getRGB(), plain.getRGB(CardDraw.WIDTH - 60, barY));
        assertClose(from, new Color(styled.getRGB(48, barY)), 6);
        assertClose(to, new Color(styled.getRGB(CardDraw.WIDTH - 48, barY)), 6);

        // 이름표: 띠의 오른쪽 끝(그림 자리)은 이름표 색, 띠 바깥은 그대로 바탕색
        assertClose(new Color(0xE8590C), new Color(styled.getRGB(CardDraw.WIDTH - 60, 92)), 30);
        assertEquals(0xFF101114, styled.getRGB(CardDraw.WIDTH - 20, 92));
        // 아바타 장식: 아바타(x 40 ~ 156) 바깥으로 1.2배만큼 나온 자리에 장식 색
        assertClose(new Color(0x12B886), new Color(styled.getRGB(34, 92)), 40);
        assertEquals(0xFF101114, plain.getRGB(34, 92));
    }

    @Test
    void everyNameFontIsBundled() {
        String fallback = CardFonts.system(700, 20).getFamily();
        int bundled = 0;
        for (int fontId = 0; fontId <= 20; fontId++) {
            CardFonts.Family family = new ProfileDecor.NameStyle(fontId, 1, List.of()).family();
            if (family != null) {
                bundled++;
                assertNotEquals(fallback, CardFonts.font(family, 700, 20, 0).getFamily(), "글꼴 " + fontId);
            }
        }
        assertEquals(12, bundled);
        // 기본 글꼴(11)과 넣지 않은 글꼴(5 · 7 · 9)은 카드의 기본 글꼴로 그린다.
        for (int fontId : new int[]{0, 5, 7, 9, 11, 17}) {
            assertEquals(null, new ProfileDecor.NameStyle(fontId, 1, List.of()).family());
        }
    }

    @Test
    void nameStyleUsesGradientOnlyForMultiColorEffects() {
        List<Color> two = List.of(Color.RED, Color.BLUE);
        assertTrue(new ProfileDecor.NameStyle(11, 2, two).isGradient());
        assertTrue(new ProfileDecor.NameStyle(11, 6, two).isGradient());
        assertTrue(!new ProfileDecor.NameStyle(11, 1, two).isGradient());
        assertTrue(!new ProfileDecor.NameStyle(11, 5, two).isGradient());
        assertTrue(!new ProfileDecor.NameStyle(11, 2, List.of(Color.RED)).isGradient());
    }

    private static void assertClose(Color expected, Color actual, int tolerance) {
        assertTrue(Math.abs(expected.getRed() - actual.getRed()) <= tolerance
                        && Math.abs(expected.getGreen() - actual.getGreen()) <= tolerance
                        && Math.abs(expected.getBlue() - actual.getBlue()) <= tolerance,
                "expected " + expected + " but was " + actual);
    }

    /** 가운데가 뚫린 고리 모양 장식 (288 × 288) */
    private static BufferedImage decoration() {
        BufferedImage image = new BufferedImage(288, 288, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x12B886));
        g.setStroke(new java.awt.BasicStroke(26));
        g.drawOval(14, 14, 260, 260);
        g.dispose();
        return image;
    }

    /** 오른쪽 끝에만 그림이 있는 이름표 (448 × 84) */
    private static BufferedImage nameplate() {
        BufferedImage image = new BufferedImage(448, 84, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setPaint(new GradientPaint(200, 0, new Color(0xE8, 0x59, 0x0C, 0), 330, 0, new Color(0xE8590C)));
        g.fillRect(200, 0, 248, 84);
        g.dispose();
        return image;
    }

    private static CardData withBanner(BufferedImage banner) {
        return new CardData("MMMMMMMM", "mmmm", 6, 1563, 1800, 7, CardTheme.BOLD.accent(0), avatar(), banner, null, 5);
    }

    private static BufferedImage solid(int rgb) {
        BufferedImage image = new BufferedImage(960, 340, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(rgb));
        g.fillRect(0, 0, 960, 340);
        g.dispose();
        return image;
    }

    /** 이름이 있는 가로줄(y = 70)에서 가장 밝은(또는 어두운) 픽셀의 밝기 */
    private static int extremeLuma(BufferedImage image, boolean brightest) {
        int result = brightest ? 0 : 255;
        for (int x = 170; x < 420; x++) {
            Color color = new Color(image.getRGB(x, 70));
            int luma = (color.getRed() + color.getGreen() + color.getBlue()) / 3;
            result = brightest ? Math.max(result, luma) : Math.min(result, luma);
        }
        return result;
    }

    @Test
    void accentIndexOutOfRangeFallsBackToFirst() {
        CardTheme theme = CardTheme.HERO;
        assertEquals(theme.accent(0), theme.accent(99));
        assertEquals(theme.accent(0), theme.accent(-1));
        assertNotEquals(theme.accent(0), theme.accent(1));
    }

    @Test
    void cardDataNormalizesBadNumbers() {
        CardData data = empty(CardTheme.DARK);
        assertEquals(1, data.level());
        assertEquals(1, data.required());
        assertEquals(0, data.xp());
        assertEquals("#?", data.rankText());
        assertEquals("", data.handle());
        assertEquals("?", data.initial());
        assertEquals("0%", data.percentText());
    }

    private static void save(BufferedImage image, String name) throws IOException {
        String dir = System.getenv("CARD_PREVIEW_DIR");
        if (dir == null || dir.isBlank()) {
            return;
        }
        File folder = new File(dir);
        folder.mkdirs();
        ImageIO.write(image, "png", new File(folder, name + ".png"));
    }

    private static BufferedImage avatar() {
        BufferedImage image = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setPaint(new GradientPaint(0, 0, new Color(0xFF7A90), 256, 256, new Color(0x4C6EF5)));
        g.fillRect(0, 0, 256, 256);
        g.setColor(Color.WHITE);
        g.fillOval(78, 60, 100, 100);
        g.fillOval(38, 170, 180, 160);
        g.dispose();
        return image;
    }

    private static BufferedImage banner() {
        BufferedImage image = new BufferedImage(960, 340, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(0x4C6EF5));
        g.fillRect(0, 0, 960, 340);
        g.setColor(new Color(0x364FC7));
        g.fillRect(0, 0, 960, 130);
        g.setColor(new Color(0xFFD8A8));
        g.fillOval(630, 50, 160, 160);
        g.setColor(new Color(0x1B2A5C));
        g.fillPolygon(new int[]{0, 150, 290, 430, 580, 720, 960, 960, 0}, new int[]{280, 150, 250, 120, 260, 180, 290, 340, 340}, 9);
        g.dispose();
        return image;
    }
}
