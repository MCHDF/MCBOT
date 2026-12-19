package me.mchdf.mcbot.xp.card.theme;

import me.mchdf.mcbot.xp.card.CardData;
import me.mchdf.mcbot.xp.card.CardDraw;
import me.mchdf.mcbot.xp.card.CardFonts.Family;
import me.mchdf.mcbot.xp.card.CardPainter;
import me.mchdf.mcbot.xp.card.CardText;
import me.mchdf.mcbot.xp.card.CardText.Style;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.util.Arrays;

/**
 * 2 · 볼드 블록. 배경은 두 가지: 프로필 배너가 있으면 흐리게 깐 배너, 없으면 강조 색 단색.
 * <p>
 * 배너 위에서는 글자가 묻힐 수 있어 두 가지로 대비를 만듭니다.
 * 배너가 전체적으로 밝으면 검은 글자, 어두우면 흰 글자를 쓰고,
 * 밝고 어두운 곳이 섞인 배너에 대비해 글자 · 막대 둘레에 반대색의 부드러운 후광을 깝니다.
 */
public final class BoldCard implements CardPainter {

    private static final Color INK = CardDraw.hex("#111111");

    private static final Style NAME = new Style(Family.GROTESK, 900, 40, -0.02f);
    private static final Style HANDLE = new Style(Family.GROTESK, 500, 18);
    private static final Style CAPTION = new Style(Family.GROTESK, 700, 18);
    private static final Style LABEL = new Style(Family.GROTESK, 700, 18, 0.12f);
    private static final Style LEVEL = new Style(Family.GROTESK, 700, 150, -0.05f);
    private static final Style INITIAL = new Style(Family.GROTESK, 900, 44);

    private static final int BANNER_BLUR = 6;
    private static final Color LIGHT_INK = Color.WHITE;
    /** 배너의 평균 밝기(0 ~ 1)가 이보다 낮으면 흰 글자를 씁니다. */
    private static final double DARK_BANNER = 0.45;
    /** 후광이 퍼지는 정도(px) */
    private static final int HALO_BLUR = 5;
    /** 흐리면 가는 글자의 후광이 거의 사라지므로 이만큼 진하게 키웁니다. */
    private static final float HALO_GAIN = 4f;
    private static final float HALO_OPACITY = 0.85f;

    @Override
    public void paint(Graphics2D g, CardData data) {
        Color accent = data.accent();
        if (data.banner() == null) {
            CardDraw.fillRect(g, 0, 0, CardDraw.WIDTH, CardDraw.HEIGHT, accent);
            foreground(g, data, INK, accent);
            return;
        }

        BufferedImage banner = CardDraw.blur(CardDraw.cover(data.banner(), CardDraw.WIDTH, CardDraw.HEIGHT), BANNER_BLUR);
        g.drawImage(banner, 0, 0, null);

        boolean dark = brightness(banner) < DARK_BANNER;
        Color ink = dark ? LIGHT_INK : INK;
        // 글자색 바탕(아바타 머리글자 칸, RANK 알약) 위의 글자: 검은 바탕에는 강조 색, 흰 바탕에는 검정
        Color onInk = dark ? INK : accent;
        Color halo = dark ? Color.BLACK : Color.WHITE;

        // 글자와 막대를 따로 그려 둔 뒤, 그 모양을 흐리게 번지게 한 후광을 먼저 깔고 그 위에 올린다.
        // 리더보드처럼 카드를 줄여 그릴 때도 흐려지지 않도록 실제 픽셀 크기로 그린다.
        double scale = Math.max(0.1, g.getTransform().getScaleX());
        int width = (int) Math.ceil(CardDraw.WIDTH * scale);
        int height = (int) Math.ceil(CardDraw.HEIGHT * scale);
        BufferedImage layer = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D layerGraphics = layer.createGraphics();
        try {
            CardDraw.quality(layerGraphics);
            layerGraphics.scale(scale, scale);
            foreground(layerGraphics, data, ink, onInk);
        } finally {
            layerGraphics.dispose();
        }
        BufferedImage glow = glow(layer, halo, Math.max(1, (int) Math.round(HALO_BLUR * scale)));

        Composite oldComposite = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, HALO_OPACITY));
        g.drawImage(glow, 0, 0, CardDraw.WIDTH, CardDraw.HEIGHT, null);
        g.setComposite(oldComposite);
        g.drawImage(layer, 0, 0, CardDraw.WIDTH, CardDraw.HEIGHT, null);
    }

    /**
     * 배경을 뺀 나머지(아바타, 글자, 막대)를 그립니다.
     *
     * @param ink   글자 · 막대 색
     * @param onInk {@code ink}로 칠한 바탕 위에 올리는 글자 색
     */
    private static void foreground(Graphics2D g, CardData data, Color ink, Color onInk) {
        float left = 44;
        float top = 36;
        float bottom = CardDraw.HEIGHT - 36;
        float columnRight = CardDraw.WIDTH - 44;
        float columnLeft = columnRight - 220;
        float leftEnd = columnLeft - 40;

        // 아바타 (96px, 둥근 사각형)
        CardDraw.avatar(g, data, left, top, 96, 22, ink, onInk, INITIAL);

        // 이름 · 사용자명 (아바타 옆, 세로 가운데)
        float textLeft = left + 96 + 24;
        float nameHeight = 40 * 1.1f;
        String handle = data.handle();
        float handleHeight = handle.isEmpty() ? 0 : 4 + CardText.lineHeightPx(g, HANDLE, CardText.NORMAL);
        float nameTop = top + (96 - nameHeight - handleHeight) / 2f;
        float nameWidth = leftEnd - textLeft;
        CardText.draw(g, CardText.ellipsize(g, data.displayName(), NAME, nameWidth), textLeft, nameTop, 1.1f, NAME, ink);
        if (!handle.isEmpty()) {
            CardText.draw(g, CardText.ellipsize(g, handle, HANDLE, nameWidth), textLeft, nameTop + nameHeight + 4, CardText.NORMAL, HANDLE, ink);
        }

        // 진행 막대 (테두리 3px 안쪽에 4px 띄우고 채움)
        float barTop = bottom - 32;
        float barWidth = leftEnd - left;
        CardDraw.strokeRound(g, left, barTop, barWidth, 32, 16, 3, ink);
        CardDraw.fillRound(g, left + 7, barTop + 7, (barWidth - 14) * data.progress(), 18, 10, ink);

        // 막대 위 설명
        float captionTop = barTop - 12 - CardText.lineHeightPx(g, CAPTION, CardText.NORMAL);
        CardText.draw(g, "XP " + CardData.number(data.xp()) + " / " + CardData.number(data.required()), left, captionTop, CardText.NORMAL, CAPTION, ink);
        CardText.drawRight(g, data.percentText(), leftEnd, captionTop, CardText.NORMAL, CAPTION, ink);

        // 오른쪽 단: LEVEL · 큰 숫자 · RANK (위아래로 고르게 벌림)
        float labelHeight = CardText.lineHeightPx(g, LABEL, CardText.NORMAL);
        float levelHeight = 150 * 0.85f;
        float pillHeight = CardText.lineHeightPx(g, CAPTION, CardText.NORMAL) + 16;
        float gap = (bottom - top - labelHeight - levelHeight - pillHeight) / 2f;

        CardText.drawRight(g, "LEVEL", columnRight, top, CardText.NORMAL, LABEL, ink);

        // 세 자리 이상이면 단 너비에 맞게 글자를 줄이고, 줄어든 만큼 세로 가운데로 내린다.
        String level = String.valueOf(data.level());
        Style levelStyle = fit(g, level, LEVEL, 220);
        float levelTop = top + labelHeight + gap + (levelHeight - levelStyle.size() * 0.85f) / 2f;
        CardText.drawRight(g, level, columnRight, levelTop, 0.85f, levelStyle, ink);

        String rank = "RANK " + data.rankText();
        float pillWidth = CardText.width(g, rank, CAPTION) + 36;
        float pillTop = bottom - pillHeight;
        CardDraw.fillRound(g, columnRight - pillWidth, pillTop, pillWidth, pillHeight, 999, ink);
        CardText.draw(g, rank, columnRight - pillWidth + 18, pillTop + 8, CardText.NORMAL, CAPTION, onInk);
    }

    /** 이미지의 평균 밝기 (0 = 검정, 1 = 흰색). 사람 눈에 보이는 밝기에 가깝게 초록을 크게 칩니다. */
    private static double brightness(BufferedImage image) {
        double sum = 0;
        int count = 0;
        // 흐린 이미지라 띄엄띄엄 봐도 충분하다.
        for (int y = 0; y < image.getHeight(); y += 4) {
            for (int x = 0; x < image.getWidth(); x += 4) {
                int rgb = image.getRGB(x, y);
                sum += 0.2126 * ((rgb >> 16) & 0xFF) + 0.7152 * ((rgb >> 8) & 0xFF) + 0.0722 * (rgb & 0xFF);
                count++;
            }
        }
        return count == 0 ? 1.0 : sum / count / 255.0;
    }

    /**
     * 그려진 모양을 {@code radius}만큼 번지게 한 후광. 색은 {@code color} 하나이고 투명도만 달라집니다.
     * <p>
     * 색이 있는 이미지를 그대로 흐리면 투명한 곳의 검정이 섞여 가장자리가 어두워지므로,
     * 투명도만 따로 흐린 뒤 색을 입힙니다.
     */
    private static BufferedImage glow(BufferedImage layer, Color color, int radius) {
        int width = layer.getWidth();
        int height = layer.getHeight();
        BufferedImage alpha = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
        alpha.getRaster().setSamples(0, 0, width, height, 0,
                layer.getAlphaRaster().getSamples(0, 0, width, height, 0, (int[]) null));

        int size = radius * 2 + 1;
        float[] weights = new float[size];
        Arrays.fill(weights, 1f / size);
        ConvolveOp horizontal = new ConvolveOp(new Kernel(size, 1, weights), ConvolveOp.EDGE_ZERO_FILL, null);
        ConvolveOp vertical = new ConvolveOp(new Kernel(1, size, weights), ConvolveOp.EDGE_ZERO_FILL, null);
        // 상자 흐림을 두 번 겹치면 부드럽게 퍼진다.
        for (int pass = 0; pass < 2; pass++) {
            alpha = vertical.filter(horizontal.filter(alpha, null), null);
        }

        int[] spread = alpha.getRaster().getSamples(0, 0, width, height, 0, (int[]) null);
        int rgb = color.getRGB() & 0xFFFFFF;
        int[] pixels = new int[spread.length];
        for (int i = 0; i < spread.length; i++) {
            pixels[i] = (Math.min(255, Math.round(spread[i] * HALO_GAIN)) << 24) | rgb;
        }
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        result.setRGB(0, 0, width, height, pixels, 0, width);
        return result;
    }

    /** {@code maxWidth}에 들어갈 때까지 글자 크기를 줄입니다. */
    private static Style fit(Graphics2D g, String text, Style style, float maxWidth) {
        Style current = style;
        while (current.size() > 12 && CardText.width(g, text, current) > maxWidth) {
            current = current.size(current.size() - 2);
        }
        return current;
    }
}
