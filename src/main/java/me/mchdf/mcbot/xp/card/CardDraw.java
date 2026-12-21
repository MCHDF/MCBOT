package me.mchdf.mcbot.xp.card;

import org.jetbrains.annotations.Nullable;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.util.Arrays;

/** 테마들이 같이 쓰는 그리기 도구 */
public final class CardDraw {

    /** 카드 크기 (px) */
    public static final int WIDTH = 934;
    public static final int HEIGHT = 282;

    private CardDraw() {
    }

    /** 글자와 도형을 매끄럽게 그리도록 설정합니다. */
    public static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    }

    public static Color hex(String hex) {
        return Color.decode(hex);
    }

    /** 색에 투명도(0.0 ~ 1.0)를 입힙니다. */
    public static Color alpha(Color color, double opacity) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), (int) Math.round(255 * opacity));
    }

    // ------------------------------------------------------------------ 도형

    public static void fillRect(Graphics2D g, double x, double y, double w, double h, Color color) {
        g.setColor(color);
        g.fill(new java.awt.geom.Rectangle2D.Double(x, y, w, h));
    }

    /** 모서리 반지름이 {@code radius}인 사각형을 채웁니다. 반지름은 CSS처럼 짧은 변의 절반까지만 적용됩니다. */
    public static void fillRound(Graphics2D g, double x, double y, double w, double h, double radius, Color color) {
        if (w <= 0 || h <= 0) {
            return;
        }
        g.setColor(color);
        g.fill(round(x, y, w, h, radius));
    }

    /**
     * CSS의 {@code box-sizing: border-box} 테두리처럼, 상자 안쪽으로 {@code thickness}만큼 선을 그립니다.
     */
    public static void strokeRound(Graphics2D g, double x, double y, double w, double h, double radius, double thickness, Color color) {
        g.setColor(color);
        g.setStroke(new BasicStroke((float) thickness));
        double half = thickness / 2.0;
        g.draw(round(x + half, y + half, w - thickness, h - thickness, Math.max(0, radius - half)));
    }

    public static void fillCircle(Graphics2D g, double x, double y, double size, Color color) {
        g.setColor(color);
        g.fill(new Ellipse2D.Double(x, y, size, size));
    }

    public static Shape round(double x, double y, double w, double h, double radius) {
        double r = Math.max(0, Math.min(radius, Math.min(w, h) / 2.0));
        return new RoundRectangle2D.Double(x, y, w, h, r * 2, r * 2);
    }

    /**
     * 가로 진행 막대. 채워진 부분도 같은 반지름으로 둥글립니다.
     *
     * @param track 바탕 색 (null이면 바탕을 그리지 않음)
     */
    public static void bar(Graphics2D g, double x, double y, double w, double h, double radius,
                           double progress, @Nullable Color track, Color fill) {
        if (track != null) {
            fillRound(g, x, y, w, h, radius, track);
        }
        double filled = w * Math.max(0, Math.min(1, progress));
        if (filled <= 0) {
            return;
        }
        // 바탕이 둥글면 채운 부분이 바탕 밖으로 나가지 않도록 바탕 모양으로 자른다 (CSS overflow: hidden).
        Shape oldClip = g.getClip();
        g.clip(round(x, y, w, h, radius));
        fillRound(g, x, y, filled, h, radius, fill);
        g.setClip(oldClip);
    }

    // ------------------------------------------------------------------ 아바타

    /**
     * 프로필 사진을 그립니다. 사진이 없으면 {@code background} 위에 머리글자를 그립니다.
     *
     * @param radius       모서리 반지름. 원으로 그리려면 {@code size / 2} 이상을 주면 됩니다.
     * @param initialStyle 머리글자 글꼴
     */
    public static void avatar(Graphics2D g, CardData data, double x, double y, double size, double radius,
                              Color background, Color foreground, CardText.Style initialStyle) {
        Shape shape = round(x, y, size, size, radius);
        if (data.avatar() == null) {
            g.setColor(background);
            g.fill(shape);
            CardText.drawCentered(g, data.initial(), (float) x, (float) y, (float) size, (float) size, initialStyle, foreground);
            return;
        }
        Shape oldClip = g.getClip();
        g.clip(shape);
        // 투명한 아바타 뒤가 비지 않도록 바탕색을 먼저 깐다.
        g.setColor(background);
        g.fill(shape);
        int pixels = (int) Math.ceil(size * Math.max(1.0, g.getTransform().getScaleX()));
        BufferedImage scaled = cover(data.avatar(), pixels, pixels);
        g.drawImage(scaled, (int) Math.round(x), (int) Math.round(y), (int) Math.ceil(size), (int) Math.ceil(size), null);
        g.setClip(oldClip);
    }

    // ------------------------------------------------------------------ 이미지

    /**
     * 이미지를 {@code w × h}를 꽉 채우도록 줄이고 가운데를 잘라냅니다 (CSS object-fit: cover).
     * 한 번에 크게 줄이면 거칠어지므로 절반씩 줄입니다.
     */
    public static BufferedImage cover(BufferedImage source, int w, int h) {
        double scale = Math.max((double) w / source.getWidth(), (double) h / source.getHeight());
        int targetW = Math.max(w, (int) Math.round(source.getWidth() * scale));
        int targetH = Math.max(h, (int) Math.round(source.getHeight() * scale));

        BufferedImage current = source;
        int currentW = source.getWidth();
        int currentH = source.getHeight();
        while (currentW / 2 >= targetW && currentH / 2 >= targetH) {
            currentW /= 2;
            currentH /= 2;
            current = resize(current, currentW, currentH);
        }
        current = resize(current, targetW, targetH);

        BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = result.createGraphics();
        g.drawImage(current, (w - targetW) / 2, (h - targetH) / 2, null);
        g.dispose();
        return result;
    }

    private static BufferedImage resize(BufferedImage source, int w, int h) {
        BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = result.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(source, 0, 0, w, h, null);
        g.dispose();
        return result;
    }

    /**
     * 이미지를 흐리게 만듭니다 (CSS filter: blur와 비슷한 결과).
     * 가장자리가 어두워지지 않도록 가장자리 픽셀을 늘려 붙인 뒤 흐리고 다시 잘라냅니다.
     *
     * @param radius 흐림 정도 (px)
     */
    public static BufferedImage blur(BufferedImage source, int radius) {
        if (radius <= 0) {
            return source;
        }
        int w = source.getWidth();
        int h = source.getHeight();
        BufferedImage padded = new BufferedImage(w + radius * 2, h + radius * 2, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = padded.createGraphics();
        // 가장자리 늘리기: 전체를 살짝 키워 깔고 그 위에 원본을 올린다.
        g.drawImage(source, 0, 0, padded.getWidth(), padded.getHeight(), null);
        g.setComposite(AlphaComposite.Src);
        g.drawImage(source, radius, radius, null);
        g.dispose();

        int size = radius * 2 + 1;
        float[] weights = new float[size];
        Arrays.fill(weights, 1f / size);
        ConvolveOp horizontal = new ConvolveOp(new Kernel(size, 1, weights), ConvolveOp.EDGE_NO_OP, null);
        ConvolveOp vertical = new ConvolveOp(new Kernel(1, size, weights), ConvolveOp.EDGE_NO_OP, null);
        BufferedImage current = padded;
        // 상자 흐림을 두 번 겹치면 가우시안에 가까워진다.
        for (int pass = 0; pass < 2; pass++) {
            current = vertical.filter(horizontal.filter(current, null), null);
        }
        return current.getSubimage(radius, radius, w, h);
    }

    /**
     * 이미지를 어둡게 만들고 채도를 조절합니다 (CSS filter: brightness · saturate와 비슷한 결과).
     * 배너를 배경으로 깔 때 그 위의 밝은 글자가 묻히지 않게 하려고 씁니다. 결과는 불투명합니다.
     *
     * @param brightness 밝기 배율 (1 = 그대로, 0.4 = 60% 어둡게)
     * @param saturation 채도 배율 (1 = 그대로, 0 = 흑백)
     */
    public static BufferedImage dim(BufferedImage source, double brightness, double saturation) {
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
                    | dimChannel((gray + (red - gray) * saturation) * brightness) << 16
                    | dimChannel((gray + (green - gray) * saturation) * brightness) << 8
                    | dimChannel((gray + (blue - gray) * saturation) * brightness);
        }
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        result.setRGB(0, 0, width, height, pixels, 0, width);
        return result;
    }

    private static int dimChannel(double value) {
        return (int) Math.max(0, Math.min(255, Math.round(value)));
    }
}
