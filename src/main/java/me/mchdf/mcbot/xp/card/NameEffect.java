package me.mchdf.mcbot.xp.card;

import me.mchdf.mcbot.xp.card.CardText.Glyph;
import me.mchdf.mcbot.xp.card.CardText.Style;
import me.mchdf.mcbot.xp.card.ProfileDecor.Moment;
import me.mchdf.mcbot.xp.card.ProfileDecor.NameStyle;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.MultipleGradientPaint.CycleMethod;
import java.awt.Paint;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * Discord 표시 이름 스타일의 효과(그라데이션 · 네온 · 툰 · 팝 · 글로우 · 프리즘 · 구미)를 그립니다.
 * <p>
 * 모양과 움직임은 Discord 클라이언트의 CSS를 그대로 옮긴 것입니다: 길이는 글자 크기(em)에 비례하고,
 * 움직임은 4초에 한 바퀴(프리즘은 2초)이며 앞쪽 절반쯤에서 움직이고 나머지는 멈춰 있습니다.
 * 정지 카드({@link Moment#STILL})에서는 움직이기 전 모습을 그립니다.
 * <p>
 * Discord와 다른 점: 배경과 대비가 낮은 색을 밝게 고치지 않습니다 (카드 배경이 배너 · 이름표에 따라 달라서).
 */
public final class NameEffect {

    /** 효과가 한 바퀴 도는 시간 (ms) */
    public static final int LOOP_MS = 4000;
    private static final int PRISM_LOOP_MS = 2000;
    /** 구미: 글자마다 이만큼씩 늦게 움직인다 (한 바퀴에 대한 비율, 50ms) */
    private static final double GUMMY_DELAY = 50.0 / LOOP_MS;
    /** CSS의 1px. Discord는 이름을 16px로 그리므로 em으로 바꿔 글자 크기에 비례하게 한다. */
    private static final float PX = 1 / 16f;

    private static final double[] POP_AT = {0, .18, .35, .50, 1};
    private static final double[] POP_TEXT = {0, -.05, .08, 0, 0};
    private static final double[] POP_BASE = {.08, .13, 0, .08, .08};
    private static final double[] NEON_AT = {0, .15, .16, .18, .20, .22, .23, .25, .28, .50, 1};
    private static final double[] NEON_DIM = {0, 0, 1, 0, 0, 1, 0, 0, 1, 0, 0};
    private static final double[] GUMMY_AT = {0, .07, .14, .21, .28, .35, 1};
    private static final double[] GUMMY_X = {1, 1.28, .82, 1.1, .96, 1, 1};
    private static final double[] GUMMY_Y = {1, .72, 1.18, .9, 1.04, 1, 1};
    private static final float[] TOON_STOPS = {0, .08f, .15f, .25f, .45f, .55f, .75f, .83f, .90f, 1};

    private NameEffect() {
    }

    /**
     * 이름을 스타일의 효과로 그립니다.
     *
     * @param name   색이 하나 이상 있는 스타일
     * @param moment 움직이는 카드의 지금 시각. 정지 카드는 {@link Moment#STILL}
     */
    public static void draw(Graphics2D g, String text, float x, float baseline, Style style, NameStyle name, Moment moment) {
        List<Color> colors = name.colors();
        Color main = colors.get(0);
        Rectangle2D box = CardText.box(g, text, x, baseline, style);
        if (text.isBlank() || box.getWidth() < 1) {
            CardText.drawBaseline(g, text, x, baseline, style, main);
            return;
        }
        float em = style.size();
        double progress = moment.progress();
        switch (name.effectId()) {
            case 2 -> CardText.drawBaseline(g, text, x, baseline, style, diagonal(box, colors));
            case 3 -> neon(g, CardText.outline(g, text, x, baseline, style), em, main, progress);
            case 4 -> toon(g, CardText.outline(g, text, x, baseline, style), box, em, main, progress);
            case 5 -> pop(g, CardText.outline(g, text, x, baseline, style), box, em, main, progress);
            case 6 -> {
                Paint paint = diagonal(box, colors);
                blurred(g, paint, em * 0.16f, 2, CardText.outline(g, text, x, baseline, style));
                CardText.drawBaseline(g, text, x, baseline, style, paint);
            }
            case 7 -> {
                double turns = progress * moment.turns(PRISM_LOOP_MS);
                CardText.drawBaseline(g, text, x, baseline, style, prism(g, text, x, style, colors, turns - Math.floor(turns)));
            }
            case 8 -> gummy(g, CardText.glyphs(g, text, x, baseline, style), box, colors, moment.isStill() ? -1 : progress);
            default -> CardText.drawBaseline(g, text, x, baseline, style, main);
        }
    }

    // ------------------------------------------------------------------ 효과

    /** 흰 글자 + 채도를 올린 외곽선 + 주색 번짐. 한 바퀴에 세 번 글자색이 옅은 주색으로 깜빡인다. */
    private static void neon(Graphics2D g, Shape text, float em, Color main, double progress) {
        float[] hsl = hsl(main);
        Color stroke = rgb(hsl[0], Math.min(1, 1.2f * hsl[1]), Math.min(0.6f, hsl[2] + 0.1f));
        // CSS: hsl(h, s * 1.1 + 10, 85). 회색(채도 0)은 그대로 회색으로 둔다.
        Color dimmed = rgb(hsl[0], hsl[1] < 0.01f ? hsl[1] : Math.min(1, hsl[1] * 1.1f + 0.1f), 0.85f);
        Shape outer = stroked(text, em * (PX + 0.04f));
        blurred(g, main, em * 0.135f, 1, outer, text);
        g.setPaint(stroke);
        g.fill(outer);
        g.setPaint(mix(Color.WHITE, dimmed, keyframes(progress, NEON_AT, NEON_DIM, .24, .31, .36, .93)));
        g.fill(text);
    }

    /** 어두운 외곽선 + 흰색 → 밝은색 → 주색 세로 그라데이션. 글자 높이의 4배짜리 그라데이션이 위로 한 번 흘러간다. */
    private static void toon(Graphics2D g, Shape text, Rectangle2D box, float em, Color main, double progress) {
        float[] hsl = hsl(main);
        Color light1 = rgb(hsl[0], hsl[1], Math.min(1, 1.2f * hsl[2]));
        Color light2 = rgb(hsl[0], hsl[1], Math.min(1, 1.6f * hsl[2]));
        g.setPaint(rgb(hsl[0], hsl[1], Math.max(0.12f, 0.4f * hsl[2])));
        g.fill(stroked(text, em * (1.6f * PX + 0.04f)));
        g.fill(text);
        double position = progress <= .05 ? 0 : progress >= .55 ? 1 : ease((progress - .05) / .5, .44, .29, .48, 1);
        float top = (float) (box.getMinY() - position * 3 * box.getHeight());
        g.setPaint(new LinearGradientPaint(0, top, 0, top + (float) (4 * box.getHeight()), TOON_STOPS,
                new Color[]{Color.WHITE, light2, light1, main, light2, main, Color.WHITE, light2, light1, main}));
        g.fill(text);
    }

    /** 흰 글자 + 아주 어두운 외곽선, 그 아래로 내려간 주색 받침. 글자가 떴다가 눌리고, 받침에는 밝은 띠가 지나간다. */
    private static void pop(Graphics2D g, Shape text, Rectangle2D box, float em, Color main, double progress) {
        float[] hsl = hsl(main);
        Color light1 = rgb(hsl[0], hsl[1], Math.min(1, 1.2f * hsl[2]));
        Color dark2 = rgb(hsl[0], hsl[1], 0.2f * hsl[2]);
        Shape outer = stroked(text, em * (1.2f * PX + 0.04f));

        Graphics2D base = (Graphics2D) g.create();
        base.translate(0, em * keyframes(progress, POP_AT, POP_BASE, .44, .29, .48, 1));
        base.setPaint(popShine(box, progress >= .5 ? 1 : ease(progress / .5, .44, .29, .48, 1), main, light1));
        base.fill(outer);
        base.fill(text);
        base.dispose();

        Graphics2D top = (Graphics2D) g.create();
        top.translate(0, em * keyframes(progress, POP_AT, POP_TEXT, .44, .29, .48, 1));
        top.setPaint(dark2);
        top.fill(outer);
        top.setPaint(Color.WHITE);
        top.fill(text);
        top.dispose();
    }

    /**
     * 팝 받침의 칠. CSS: {@code linear-gradient(to bottom left, …)}를 글자 상자의 2배 크기로 깔고
     * 위치를 {@code 100% 0}에서 {@code 0 100%}로 옮긴다 ({@code shift} 0 ~ 1).
     */
    private static Paint popShine(Rectangle2D box, double shift, Color main, Color light1) {
        double w = box.getWidth();
        double h = box.getHeight();
        double norm = Math.hypot(2 * w, 2 * h);
        double dx = -2 * h / norm;
        double dy = 2 * w / norm;
        double half = 4 * w * h / norm;
        double cx = box.getMinX() + w * shift;
        double cy = box.getMinY() + h * (1 - shift);
        return new LinearGradientPaint(new Point2D.Double(cx - dx * half, cy - dy * half), new Point2D.Double(cx + dx * half, cy + dy * half),
                new float[]{0.06f, 0.2f, 0.5f, 0.56f, 0.7f}, new Color[]{light1, main, main, light1, main});
    }

    /** 색띠가 가로로 한 바퀴 돌고 왼쪽으로 흐른다. 띠 한 바퀴의 폭은 Discord처럼 글자 수 × 숫자 0의 폭 */
    private static Paint prism(Graphics2D g, String text, float x, Style style, List<Color> colors, double shift) {
        if (colors.size() < 2) {
            return colors.get(0);
        }
        int count = colors.size();
        float[] stops = new float[count + 1];
        Color[] ring = new Color[count + 1];
        for (int i = 0; i <= count; i++) {
            stops[i] = i / (float) count;
            ring[i] = colors.get(i % count);
        }
        float cycle = Math.max(CardText.width(g, "0", style) * text.codePointCount(0, text.length()), style.size() * 38 * PX);
        float start = (float) (x - cycle * shift);
        return new LinearGradientPaint(new Point2D.Float(start, 0), new Point2D.Float(start + cycle, 0), stops, ring, CycleMethod.REPEAT);
    }

    /**
     * 글자마다 색을 번갈아 칠하고, 왼쪽부터 차례로 찌그러졌다 돌아온다.
     *
     * @param progress 한 바퀴 중 지금 위치. 음수면 움직이지 않는다.
     */
    private static void gummy(Graphics2D g, List<Glyph> glyphs, Rectangle2D box, List<Color> colors, double progress) {
        int letter = 0;
        for (Glyph glyph : glyphs) {
            if (glyph.blank()) {
                continue;
            }
            Shape shape = glyph.outline();
            if (progress >= 0) {
                double own = progress - letter * GUMMY_DELAY;
                own -= Math.floor(own);
                double centerX = glyph.x() + glyph.advance() / 2;
                AffineTransform squish = AffineTransform.getTranslateInstance(centerX, box.getCenterY());
                squish.scale(keyframes(own, GUMMY_AT, GUMMY_X, .44, .29, .48, 1), keyframes(own, GUMMY_AT, GUMMY_Y, .44, .29, .48, 1));
                squish.translate(-centerX, -box.getCenterY());
                shape = squish.createTransformedShape(shape);
            }
            g.setPaint(colors.get(letter % colors.size()));
            g.fill(shape);
            letter++;
        }
    }

    // ------------------------------------------------------------------ 칠 · 모양

    /** CSS: {@code linear-gradient(to bottom right, 색들을 10% ~ 90%에 고르게)} */
    private static Paint diagonal(Rectangle2D box, List<Color> colors) {
        if (colors.size() < 2) {
            return colors.get(0);
        }
        double w = box.getWidth();
        double h = box.getHeight();
        double norm = Math.hypot(w, h);
        double dx = h / norm;
        double dy = w / norm;
        double half = w * h / norm;
        float[] stops = new float[colors.size()];
        for (int i = 0; i < stops.length; i++) {
            stops[i] = 0.1f + 0.8f * i / (stops.length - 1);
        }
        return new LinearGradientPaint(new Point2D.Double(box.getCenterX() - dx * half, box.getCenterY() - dy * half),
                new Point2D.Double(box.getCenterX() + dx * half, box.getCenterY() + dy * half), stops, colors.toArray(Color[]::new));
    }

    private static Shape stroked(Shape text, float width) {
        return new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(text);
    }

    /** 모양들을 {@code paint}로 칠해 흐리게 만든 것을 {@code times}번 겹쳐 그린다 (번짐). 카드를 확대해 그릴 때는 그만큼 크게 흐린다. */
    private static void blurred(Graphics2D g, Paint paint, float radius, int times, Shape... shapes) {
        Rectangle2D bounds = shapes[0].getBounds2D();
        for (Shape shape : shapes) {
            bounds = bounds.createUnion(shape.getBounds2D());
        }
        double scale = Math.max(0.01, g.getTransform().getScaleX());
        double pad = radius * 3;
        double left = bounds.getMinX() - pad;
        double top = bounds.getMinY() - pad;
        BufferedImage layer = new BufferedImage(Math.max(1, (int) Math.ceil((bounds.getWidth() + pad * 2) * scale)),
                Math.max(1, (int) Math.ceil((bounds.getHeight() + pad * 2) * scale)), BufferedImage.TYPE_INT_ARGB);
        Graphics2D l = layer.createGraphics();
        CardDraw.quality(l);
        l.scale(scale, scale);
        l.translate(-left, -top);
        l.setPaint(paint);
        for (Shape shape : shapes) {
            l.fill(shape);
        }
        l.dispose();
        BufferedImage glow = CardDraw.blur(layer, Math.max(1, (int) Math.round(radius * scale)));
        AffineTransform place = AffineTransform.getTranslateInstance(left, top);
        place.scale(1 / scale, 1 / scale);
        for (int i = 0; i < times; i++) {
            g.drawImage(glow, place, null);
        }
    }

    // ------------------------------------------------------------------ 움직임

    /** 키프레임 사이를 구간마다 CSS {@code cubic-bezier}로 부드럽게 이어 지금 값을 구한다. */
    private static double keyframes(double progress, double[] at, double[] values, double x1, double y1, double x2, double y2) {
        for (int i = 1; i < at.length; i++) {
            if (progress <= at[i]) {
                double local = (progress - at[i - 1]) / (at[i] - at[i - 1]);
                return values[i - 1] + (values[i] - values[i - 1]) * ease(local, x1, y1, x2, y2);
            }
        }
        return values[values.length - 1];
    }

    /** CSS {@code cubic-bezier(x1, y1, x2, y2)} */
    private static double ease(double progress, double x1, double y1, double x2, double y2) {
        if (progress <= 0) {
            return 0;
        }
        if (progress >= 1) {
            return 1;
        }
        double low = 0;
        double high = 1;
        double t = progress;
        for (int i = 0; i < 24; i++) {
            t = (low + high) / 2;
            double x = 3 * (1 - t) * (1 - t) * t * x1 + 3 * (1 - t) * t * t * x2 + t * t * t;
            if (x < progress) {
                low = t;
            } else {
                high = t;
            }
        }
        return 3 * (1 - t) * (1 - t) * t * y1 + 3 * (1 - t) * t * t * y2 + t * t * t;
    }

    // ------------------------------------------------------------------ 색

    private static Color mix(Color from, Color to, double amount) {
        return new Color((int) Math.round(from.getRed() + (to.getRed() - from.getRed()) * amount),
                (int) Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * amount),
                (int) Math.round(from.getBlue() + (to.getBlue() - from.getBlue()) * amount));
    }

    /** 색을 HSL로: 색상(0 ~ 360), 채도(0 ~ 1), 밝기(0 ~ 1) */
    private static float[] hsl(Color color) {
        float r = color.getRed() / 255f;
        float g = color.getGreen() / 255f;
        float b = color.getBlue() / 255f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float lightness = (max + min) / 2;
        float delta = max - min;
        if (delta == 0) {
            return new float[]{0, 0, lightness};
        }
        float saturation = delta / (1 - Math.abs(2 * lightness - 1));
        float hue = max == r ? (g - b) / delta % 6 : max == g ? (b - r) / delta + 2 : (r - g) / delta + 4;
        return new float[]{(hue * 60 + 360) % 360, Math.min(1, saturation), lightness};
    }

    private static Color rgb(float hue, float saturation, float lightness) {
        float chroma = (1 - Math.abs(2 * lightness - 1)) * saturation;
        float sector = hue / 60;
        float x = chroma * (1 - Math.abs(sector % 2 - 1));
        float m = lightness - chroma / 2;
        float[] v = switch ((int) sector) {
            case 0 -> new float[]{chroma, x, 0};
            case 1 -> new float[]{x, chroma, 0};
            case 2 -> new float[]{0, chroma, x};
            case 3 -> new float[]{0, x, chroma};
            case 4 -> new float[]{x, 0, chroma};
            default -> new float[]{chroma, 0, x};
        };
        return new Color(clamp(v[0] + m), clamp(v[1] + m), clamp(v[2] + m));
    }

    private static float clamp(float value) {
        return Math.max(0, Math.min(1, value));
    }
}
