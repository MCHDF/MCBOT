package me.mchdf.mcbot.xp.card;

import me.mchdf.mcbot.xp.card.CardFonts.Family;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.LineMetrics;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * 카드에 글자를 그리는 도구.
 * <p>
 * Java2D는 파일에서 읽은 글꼴에 없는 글자를 다른 글꼴로 대신 그려 주지 않으므로,
 * 문자열을 "같은 글꼴로 그릴 수 있는 구간"으로 나눠 구간마다 맞는 글꼴(지정 글꼴 → 한글 → 시스템)로 그립니다.
 * <p>
 * 세로 위치는 CSS와 같은 방식으로 잡습니다: 줄 상자의 위쪽({@code top})과 줄 높이를 주면
 * 글자가 줄 상자 가운데에 오도록 기준선을 계산합니다.
 */
public final class CardText {

    /** CSS의 {@code line-height: normal}. 글꼴이 정한 줄 높이를 씁니다. */
    public static final float NORMAL = -1f;

    /**
     * @param weight   CSS 굵기 (400~900)
     * @param size     px
     * @param tracking 자간 (em, CSS letter-spacing)
     */
    public record Style(Family family, int weight, float size, float tracking) {

        public Style(Family family, int weight, float size) {
            this(family, weight, size, 0f);
        }

        public Style tracking(float em) {
            return new Style(family, weight, size, em);
        }

        public Style size(float px) {
            return new Style(family, weight, px, tracking);
        }

        public Style weight(int cssWeight) {
            return new Style(family, cssWeight, size, tracking);
        }

        Font primary() {
            return CardFonts.font(family, weight, size, tracking);
        }
    }

    private record Run(String text, Font font) {
    }

    private CardText() {
    }

    // ------------------------------------------------------------------ 측정

    /** 문자열의 가로 길이(px). 자간을 포함합니다. */
    public static float width(Graphics2D g, String text, Style style) {
        FontRenderContext frc = g.getFontRenderContext();
        float width = 0;
        for (Run run : runs(text, style)) {
            width += (float) run.font.getStringBounds(run.text, frc).getWidth();
        }
        return width;
    }

    /** 줄 높이(px). {@code lineHeight}는 CSS처럼 글자 크기의 배수이고, {@link #NORMAL}이면 글꼴 기본값입니다. */
    public static float lineHeightPx(Graphics2D g, Style style, float lineHeight) {
        if (lineHeight >= 0) {
            return lineHeight * style.size;
        }
        LineMetrics metrics = style.primary().getLineMetrics("Hg", g.getFontRenderContext());
        return metrics.getAscent() + metrics.getDescent() + metrics.getLeading();
    }

    /** 줄 상자의 위쪽이 {@code top}일 때의 기준선 y */
    public static float baseline(Graphics2D g, Style style, float top, float lineHeight) {
        LineMetrics metrics = style.primary().getLineMetrics("Hg", g.getFontRenderContext());
        float content = metrics.getAscent() + metrics.getDescent();
        return top + (lineHeightPx(g, style, lineHeight) - content) / 2f + metrics.getAscent();
    }

    /** {@code maxWidth}를 넘으면 뒤를 잘라 "…"을 붙입니다. */
    public static String ellipsize(Graphics2D g, String text, Style style, float maxWidth) {
        if (width(g, text, style) <= maxWidth) {
            return text;
        }
        int[] codePoints = text.codePoints().toArray();
        for (int keep = codePoints.length - 1; keep > 0; keep--) {
            String candidate = new String(codePoints, 0, keep).stripTrailing() + "…";
            if (width(g, candidate, style) <= maxWidth) {
                return candidate;
            }
        }
        return "…";
    }

    // ------------------------------------------------------------------ 그리기

    /** 기준선 {@code baselineY}에 왼쪽 정렬로 그립니다. 그린 길이를 돌려줍니다. */
    public static float drawBaseline(Graphics2D g, String text, float x, float baselineY, Style style, Color color) {
        return drawBaseline(g, text, x, baselineY, style, (Paint) color);
    }

    /** {@link #drawBaseline(Graphics2D, String, float, float, Style, Color)}와 같지만 그라데이션 같은 칠로 그립니다. */
    public static float drawBaseline(Graphics2D g, String text, float x, float baselineY, Style style, Paint paint) {
        FontRenderContext frc = g.getFontRenderContext();
        g.setPaint(paint);
        float cursor = x;
        for (Run run : runs(text, style)) {
            g.setFont(run.font);
            g.drawString(run.text, cursor, baselineY);
            cursor += (float) run.font.getStringBounds(run.text, frc).getWidth();
        }
        return cursor - x;
    }

    /** 줄 상자의 위쪽이 {@code top}인 한 줄을 왼쪽 정렬로 그립니다. 그린 길이를 돌려줍니다. */
    public static float draw(Graphics2D g, String text, float x, float top, float lineHeight, Style style, Color color) {
        return drawBaseline(g, text, x, baseline(g, style, top, lineHeight), style, color);
    }

    /** 오른쪽 끝이 {@code right}에 오도록 그립니다. 그린 길이를 돌려줍니다. */
    public static float drawRight(Graphics2D g, String text, float right, float top, float lineHeight, Style style, Color color) {
        float width = width(g, text, style);
        // CSS는 마지막 글자 뒤에도 자간을 두므로 그대로 둔다.
        drawBaseline(g, text, right - width, baseline(g, style, top, lineHeight), style, color);
        return width;
    }

    /** 가로 중심이 {@code centerX}에 오도록 그립니다. 그린 길이를 돌려줍니다. */
    public static float drawCenter(Graphics2D g, String text, float centerX, float top, float lineHeight, Style style, Color color) {
        float width = width(g, text, style);
        drawBaseline(g, text, centerX - width / 2f, baseline(g, style, top, lineHeight), style, color);
        return width;
    }

    /** 상자({@code x, y, w, h})의 한가운데에 그립니다. 아바타 머리글자 같은 곳에 씁니다. */
    public static void drawCentered(Graphics2D g, String text, float x, float y, float w, float h, Style style, Color color) {
        float lineHeight = lineHeightPx(g, style, NORMAL);
        float top = y + (h - lineHeight) / 2f;
        drawCenter(g, text, x + w / 2f, top, NORMAL, style, color);
    }

    // ------------------------------------------------------------------ 윤곽

    /**
     * 글자 하나의 윤곽.
     *
     * @param x       글자가 시작하는 가로 위치
     * @param advance 다음 글자까지의 거리
     * @param blank   공백처럼 그릴 것이 없는 글자인지
     */
    public record Glyph(Shape outline, float x, float advance, boolean blank) {
    }

    /** 기준선 {@code baselineY}에 그렸을 때의 글자 윤곽 (칠하지 않고 모양만). 외곽선 · 번짐 같은 효과를 그릴 때 씁니다. */
    public static Shape outline(Graphics2D g, String text, float x, float baselineY, Style style) {
        FontRenderContext frc = g.getFontRenderContext();
        Path2D outline = new Path2D.Float(Path2D.WIND_NON_ZERO);
        float cursor = x;
        for (Run run : runs(text, style)) {
            if (!run.text.isBlank()) {
                outline.append(new TextLayout(run.text, run.font, frc).getOutline(AffineTransform.getTranslateInstance(cursor, baselineY)), false);
            }
            cursor += (float) run.font.getStringBounds(run.text, frc).getWidth();
        }
        return outline;
    }

    /** {@link #outline}과 같지만 글자(코드 포인트)마다 따로 돌려줍니다. 글자 사이를 좁히는 커닝은 하지 않습니다. */
    public static List<Glyph> glyphs(Graphics2D g, String text, float x, float baselineY, Style style) {
        FontRenderContext frc = g.getFontRenderContext();
        List<Glyph> glyphs = new ArrayList<>();
        float cursor = x;
        for (Run run : runs(text, style)) {
            for (int i = 0; i < run.text.length(); ) {
                int codePoint = run.text.codePointAt(i);
                i += Character.charCount(codePoint);
                String one = Character.toString(codePoint);
                float advance = (float) run.font.getStringBounds(one, frc).getWidth();
                boolean blank = one.isBlank();
                Shape shape = blank ? new Path2D.Float()
                        : new TextLayout(one, run.font, frc).getOutline(AffineTransform.getTranslateInstance(cursor, baselineY));
                glyphs.add(new Glyph(shape, cursor, advance, blank));
                cursor += advance;
            }
        }
        return glyphs;
    }

    /** 기준선 {@code baselineY}에 그렸을 때 글자가 차지하는 상자 (CSS의 글자 상자: 가로는 글자 길이, 세로는 글꼴의 위 · 아래 높이) */
    public static Rectangle2D box(Graphics2D g, String text, float x, float baselineY, Style style) {
        LineMetrics metrics = style.primary().getLineMetrics("Hg", g.getFontRenderContext());
        return new Rectangle2D.Float(x, baselineY - metrics.getAscent(), width(g, text, style), metrics.getAscent() + metrics.getDescent());
    }

    // ------------------------------------------------------------------ 글꼴 고르기

    private static List<Run> runs(String text, Style style) {
        Font primary = style.primary();
        Font korean = CardFonts.font(Family.KR, style.weight, style.size, style.tracking);
        Font system = CardFonts.system(style.weight, style.size);

        List<Run> runs = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        Font currentFont = null;
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            i += Character.charCount(codePoint);

            Font font;
            if (primary.canDisplay(codePoint)) {
                font = primary;
            } else if (korean.canDisplay(codePoint)) {
                font = korean;
            } else {
                font = system;
            }
            if (font != currentFont && !current.isEmpty()) {
                runs.add(new Run(current.toString(), currentFont));
                current.setLength(0);
            }
            currentFont = font;
            current.appendCodePoint(codePoint);
        }
        if (!current.isEmpty()) {
            runs.add(new Run(current.toString(), currentFont));
        }
        return runs;
    }
}
