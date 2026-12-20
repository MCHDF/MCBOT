package me.mchdf.mcbot.guild.card;

import me.mchdf.mcbot.xp.card.CardDraw;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 서버 카드가 여러 입력에서 오류 없이 그려지는지 확인합니다.
 * <p>
 * 눈으로 확인하려면 환경 변수 {@code CARD_PREVIEW_DIR}에 폴더를 지정하고 테스트를 돌리면
 * 그 폴더에 PNG가 저장됩니다.
 */
class GuildCardRendererTest {

    @Test
    void rendersPlainCard() throws IOException {
        check(new GuildCardData("별빛 마을", "2026년 3월 14일 개설 · 소유자 하늘고래", 128, 41, 19, 2, null, null), "guild-plain");
    }

    @Test
    void rendersBannerCardWithIcon() throws IOException {
        check(new GuildCardData("별빛 마을", "2026년 3월 14일 개설 · 소유자 하늘고래", 128, 41, 19, 2,
                gradient(256, 256, 0xFF7A90, 0x4C6EF5), gradient(960, 540, 0x27327F, 0xFFB36B)), "guild-banner");
    }

    @Test
    void rendersExtremeValues() throws IOException {
        check(new GuildCardData("Very Long Server Name 아주아주 긴 서버 이름입니다 정말 길어요 끝까지 가 봅시다",
                "2015년 12월 31일 개설 · 소유자 a_very_long_username_32_chars_xx 그리고 더 긴 표시 이름",
                1_234_567, 9_876_543, 1_000_500, 3, null, gradient(300, 100, 0xFFFFFF, 0xEEEEEE)), "guild-extreme");
    }

    @Test
    void rendersWithoutOnlineCountOrBoost() throws IOException {
        check(new GuildCardData("", "", 0, null, 0, 0, null, null), "guild-empty");
    }

    @Test
    void initialUsesFirstCodePoint() {
        assertEquals("별", new GuildCardData("별빛 마을", "", 0, null, 0, 0, null, null).initial());
        assertEquals("😀", new GuildCardData(" 😀 서버", "", 0, null, 0, 0, null, null).initial());
        assertEquals("?", new GuildCardData("  ", "", 0, null, 0, 0, null, null).initial());
    }

    @Test
    void dimDarkensBanner() {
        BufferedImage white = gradient(8, 8, 0xFFFFFF, 0xFFFFFF);
        int rgb = GuildCardRenderer.dim(white).getRGB(4, 4);
        assertEquals(0xFF, rgb >>> 24);
        // 흰색에 brightness(0.4)를 주면 102
        assertEquals(102, rgb & 0xFF);
    }

    private static void check(GuildCardData data, String name) throws IOException {
        BufferedImage image = GuildCardRenderer.card(data);
        assertEquals(CardDraw.WIDTH, image.getWidth());
        assertEquals(CardDraw.HEIGHT, image.getHeight());
        // 한가운데는 불투명, 모서리 끝은 둥글게 잘려 투명해야 한다.
        assertEquals(255, image.getRGB(CardDraw.WIDTH / 2, CardDraw.HEIGHT / 2) >>> 24);
        assertEquals(0, image.getRGB(0, 0) >>> 24);
        assertTrue(image.getRGB(CardDraw.WIDTH / 2, 2) >>> 24 > 0);

        String dir = System.getenv("CARD_PREVIEW_DIR");
        if (dir != null && !dir.isBlank()) {
            File folder = new File(dir);
            folder.mkdirs();
            ImageIO.write(image, "png", new File(folder, name + ".png"));
        }
    }

    private static BufferedImage gradient(int width, int height, int from, int to) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setPaint(new GradientPaint(0, 0, new Color(from), width, height, new Color(to)));
        g.fillRect(0, 0, width, height);
        g.dispose();
        return image;
    }
}
