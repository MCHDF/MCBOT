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
    void boldPicksInkByBannerBrightnessAndOnlyBoldUsesBanner() {
        for (CardTheme theme : CardTheme.values()) {
            assertEquals(theme == CardTheme.BOLD, theme.usesBanner, theme.key);
        }
        // 이름 글자가 지나가는 줄을 훑어, 가장 어두운/밝은 픽셀로 글자색을 확인한다.
        BufferedImage onLight = XPCardRenderer.card(CardTheme.BOLD, withBanner(solid(0xF4F4F4)));
        BufferedImage onDark = XPCardRenderer.card(CardTheme.BOLD, withBanner(solid(0x101010)));
        BufferedImage noBanner = XPCardRenderer.card(CardTheme.BOLD, normal(CardTheme.BOLD, 0));
        assertTrue(extremeLuma(onLight, false) < 40, "밝은 배너에서는 검은 글자");
        assertTrue(extremeLuma(onDark, true) > 215, "어두운 배너에서는 흰 글자");
        // 배너가 없으면 강조 색 단색 배경
        assertEquals(CardTheme.BOLD.accent(0).getRGB(), noBanner.getRGB(CardDraw.WIDTH / 2, 150));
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

    @Test
    void leaderboardRendersFromZeroToTenEntries() throws IOException {
        CardTheme[] themes = CardTheme.values();
        String[] names = {"별빛고양이", "새벽라떼", "하늘고래", "달토끼", "구름빵", "밤하늘", "솜사탕", "은하수", "Very Long Display Name 아주아주 긴 이름입니다 끝 Very Long Display Name", "Zed"};
        for (int count = 0; count <= 10; count++) {
            List<LeaderboardRenderer.Entry> entries = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                CardTheme theme = i == 0 ? CardTheme.BOLD : i == 1 ? CardTheme.RING : i == 2 ? CardTheme.HERO : themes[i % themes.length];
                int level = 31 - i * 3;
                CardData card = new CardData(names[i], i % 4 == 3 ? null : "user" + i, level, 1480 - i * 120, level * 300,
                        i + 1, theme.accent(0), i % 2 == 1 ? avatar() : null, null, WEEK, 5);
                entries.add(new LeaderboardRenderer.Entry(theme, card, 150L * level * (level - 1) + card.xp()));
            }
            List<BufferedImage> panels = LeaderboardRenderer.panels("MCBOT XP 리더보드", entries);
            assertEquals(count <= 1 ? 1 : count <= 3 ? 2 : 3, panels.size(), "count=" + count);
            for (int i = 0; i < panels.size(); i++) {
                BufferedImage panel = panels.get(i);
                assertEquals(1234, panel.getWidth());
                // Discord가 폭을 줄이지 않도록 모든 패널이 가로로 충분히 넓어야 한다.
                assertTrue(panel.getWidth() >= panel.getHeight() * 2, "count=" + count + " panel=" + i);
                if (count == 0 || count == 2 || count == 10) {
                    save(panel, "leaderboard-" + count + "-" + (i + 1));
                }
            }
        }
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
