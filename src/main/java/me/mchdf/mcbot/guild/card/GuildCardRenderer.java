package me.mchdf.mcbot.guild.card;

import me.mchdf.mcbot.xp.card.CardData;
import me.mchdf.mcbot.xp.card.CardDraw;
import me.mchdf.mcbot.xp.card.CardFonts.Family;
import me.mchdf.mcbot.xp.card.CardText;
import me.mchdf.mcbot.xp.card.CardText.Style;
import me.mchdf.mcbot.xp.card.XPCardRenderer;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.image.BufferedImage;

/**
 * /guild-info의 서버 카드. XP 카드와 같은 규격({@link CardDraw#WIDTH} × {@link CardDraw#HEIGHT})으로 그립니다.
 * <p>
 * 배경은 두 가지: 서버 배너가 있으면 흐리고 어둡게 만든 배너, 없으면 단색 바탕에 원 두 개.
 * 배너는 어둡게 깔기 때문에 글자는 언제나 밝은 색입니다.
 */
public final class GuildCardRenderer {

    private static final int RADIUS = 24;

    private static final Color BACKGROUND = CardDraw.hex("#173B2C");
    private static final Color CIRCLE_BACK = CardDraw.hex("#1F5240");
    private static final Color CIRCLE_FRONT = CardDraw.hex("#24634C");
    private static final Color INK = CardDraw.hex("#F4F7F2");
    private static final Color MUTED = CardDraw.hex("#C5D8CC");
    private static final Color LIME = CardDraw.hex("#D4F53C");
    /** Discord가 서버 부스트에 쓰는 분홍색과, 그 위에 올리는 글자색 */
    private static final Color BOOST = CardDraw.hex("#FF73FA");
    private static final Color ON_BOOST = CardDraw.hex("#3A0F38");

    private static final Style NAME = new Style(Family.GROTESK, 700, 44, -0.02f);
    private static final Style SUBTITLE = new Style(Family.GROTESK, 500, 18);
    private static final Style NUMBER = new Style(Family.GROTESK, 700, 46);
    private static final Style LABEL = new Style(Family.GROTESK, 500, 16, 0.08f);
    private static final Style PILL = new Style(Family.GROTESK, 700, 18);
    private static final Style INITIAL = new Style(Family.GROTESK, 900, 44);

    private static final int BANNER_BLUR = 8;
    private static final double BANNER_BRIGHTNESS = 0.4;
    private static final double BANNER_SATURATION = 0.9;

    private static final float PADDING_X = 44;
    private static final float PADDING_Y = 36;
    private static final float ICON = 96;
    private static final float STAT_GAP = 56;

    private GuildCardRenderer() {
    }

    /** 카드 한 장 (모서리 바깥은 투명) */
    public static BufferedImage card(GuildCardData data) {
        BufferedImage content = new BufferedImage(CardDraw.WIDTH, CardDraw.HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = content.createGraphics();
        try {
            CardDraw.quality(g);
            background(g, data);
            header(g, data);
            stats(g, data);
        } finally {
            g.dispose();
        }
        return XPCardRenderer.roundCorners(content, RADIUS);
    }

    private static void background(Graphics2D g, GuildCardData data) {
        if (data.banner() != null) {
            BufferedImage banner = CardDraw.blur(CardDraw.cover(data.banner(), CardDraw.WIDTH, CardDraw.HEIGHT), BANNER_BLUR);
            g.drawImage(dim(banner), 0, 0, null);
            return;
        }
        CardDraw.fillRect(g, 0, 0, CardDraw.WIDTH, CardDraw.HEIGHT, BACKGROUND);
        CardDraw.fillCircle(g, CardDraw.WIDTH + 80 - 420, -120, 420, CIRCLE_BACK);
        CardDraw.fillCircle(g, CardDraw.WIDTH - 120 - 320, CardDraw.HEIGHT + 200 - 320, 320, CIRCLE_FRONT);
    }

    /** 아이콘 · 이름 · 개설일 줄 */
    private static void header(Graphics2D g, GuildCardData data) {
        icon(g, data);

        float textLeft = PADDING_X + ICON + 24;
        float textWidth = CardDraw.WIDTH - PADDING_X - textLeft;
        float nameHeight = NAME.size() * 1.1f;
        float subtitleHeight = CardText.lineHeightPx(g, SUBTITLE, CardText.NORMAL);
        float top = PADDING_Y + (ICON - nameHeight - 6 - subtitleHeight) / 2f;

        CardText.draw(g, CardText.ellipsize(g, data.name(), NAME, textWidth), textLeft, top, 1.1f, NAME, INK);
        CardText.draw(g, CardText.ellipsize(g, data.subtitle(), SUBTITLE, textWidth), textLeft, top + nameHeight + 6,
                CardText.NORMAL, SUBTITLE, MUTED);
    }

    private static void icon(Graphics2D g, GuildCardData data) {
        Shape shape = CardDraw.round(PADDING_X, PADDING_Y, ICON, ICON, 28);
        if (data.icon() == null) {
            g.setColor(LIME);
            g.fill(shape);
            CardText.drawCentered(g, data.initial(), PADDING_X, PADDING_Y, ICON, ICON, INITIAL, BACKGROUND);
            return;
        }
        // 투명한 아이콘 뒤가 비지 않도록 바탕색을 먼저 깐다.
        g.setColor(BACKGROUND);
        g.fill(shape);
        Shape oldClip = g.getClip();
        g.clip(shape);
        g.drawImage(CardDraw.cover(data.icon(), (int) ICON, (int) ICON), (int) PADDING_X, (int) PADDING_Y, null);
        g.setClip(oldClip);
    }

    /** 아래 줄: 멤버 · 온라인 · 채널, 오른쪽 끝에 부스트 알약 */
    private static void stats(Graphics2D g, GuildCardData data) {
        float bottom = CardDraw.HEIGHT - PADDING_Y;
        float right = CardDraw.WIDTH - PADDING_X;

        if (data.boostTier() > 0) {
            String text = "부스트 LV." + data.boostTier();
            float height = CardText.lineHeightPx(g, PILL, CardText.NORMAL) + 16;
            float width = CardText.width(g, text, PILL) + 36;
            float left = right - width;
            CardDraw.fillRound(g, left, bottom - height, width, height, 999, BOOST);
            CardText.draw(g, text, left + 18, bottom - height + 8, CardText.NORMAL, PILL, ON_BOOST);
            right = left - STAT_GAP / 2f;
        }

        String members = CardData.number(data.members());
        String online = data.online() == null ? null : CardData.number(data.online());
        String channels = CardData.number(data.channels());

        // 숫자가 아주 커서 알약과 겹칠 것 같으면 들어갈 때까지 숫자 글자를 줄인다.
        Style number = NUMBER;
        while (number.size() > 24 && statsWidth(g, number, members, online, channels) > right - PADDING_X) {
            number = number.size(number.size() - 2);
        }

        float labelHeight = CardText.lineHeightPx(g, LABEL, CardText.NORMAL);
        float top = bottom - number.size() - 4 - labelHeight;
        float x = PADDING_X;
        x += stat(g, x, top, members, "멤버", number, INK) + STAT_GAP;
        if (online != null) {
            x += stat(g, x, top, online, "온라인", number, LIME) + STAT_GAP;
        }
        stat(g, x, top, channels, "채널", number, INK);
    }

    private static float statsWidth(Graphics2D g, Style number, String members, String online, String channels) {
        float width = statWidth(g, number, members, "멤버") + STAT_GAP + statWidth(g, number, channels, "채널");
        return online == null ? width : width + STAT_GAP + statWidth(g, number, online, "온라인");
    }

    private static float statWidth(Graphics2D g, Style number, String value, String label) {
        return Math.max(CardText.width(g, value, number), CardText.width(g, label, LABEL));
    }

    /** 큰 숫자와 그 아래 이름표. 차지한 너비를 돌려줍니다. */
    private static float stat(Graphics2D g, float x, float top, String value, String label, Style number, Color numberColor) {
        float numberWidth = CardText.draw(g, value, x, top, 1f, number, numberColor);
        float labelWidth = CardText.draw(g, label, x, top + number.size() + 4, CardText.NORMAL, LABEL, MUTED);
        return Math.max(numberWidth, labelWidth);
    }

    /** CSS의 {@code brightness(0.4) saturate(0.9)}처럼 채도를 조금 빼고 어둡게 만듭니다. */
    static BufferedImage dim(BufferedImage source) {
        int width = source.getWidth();
        int height = source.getHeight();
        int[] pixels = source.getRGB(0, 0, width, height, null, 0, width);
        for (int i = 0; i < pixels.length; i++) {
            int rgb = pixels[i];
            double red = (rgb >> 16) & 0xFF;
            double green = (rgb >> 8) & 0xFF;
            double blue = rgb & 0xFF;
            double gray = 0.2126 * red + 0.7152 * green + 0.0722 * blue;
            pixels[i] = 0xFF000000
                    | channel(gray + (red - gray) * BANNER_SATURATION) << 16
                    | channel(gray + (green - gray) * BANNER_SATURATION) << 8
                    | channel(gray + (blue - gray) * BANNER_SATURATION);
        }
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        result.setRGB(0, 0, width, height, pixels, 0, width);
        return result;
    }

    private static int channel(double value) {
        return (int) Math.max(0, Math.min(255, Math.round(value * BANNER_BRIGHTNESS)));
    }
}
