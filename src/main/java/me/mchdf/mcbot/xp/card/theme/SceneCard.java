package me.mchdf.mcbot.xp.card.theme;

import me.mchdf.mcbot.xp.card.CardData;
import me.mchdf.mcbot.xp.card.CardDraw;
import me.mchdf.mcbot.xp.card.CardFonts.Family;
import me.mchdf.mcbot.xp.card.CardPainter;
import me.mchdf.mcbot.xp.card.CardText;
import me.mchdf.mcbot.xp.card.CardText.Style;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Stroke;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;

/** 7 · 일러스트 등반: 밤하늘 아래 산길을 따라 정상(다음 레벨)까지 올라갑니다. */
public final class SceneCard implements CardPainter {

    private static final Color SKY = CardDraw.hex("#18244A");
    private static final Color MOON = CardDraw.hex("#F6E7B4");
    private static final Color CRATER = CardDraw.hex("#E3D194");
    private static final Color STAR = CardDraw.hex("#C9D4F5");
    private static final Color RANGE = CardDraw.hex("#223366");
    private static final Color PEAK_LIGHT = CardDraw.hex("#2E4585");
    private static final Color PEAK_SHADE = CardDraw.hex("#27397A");
    private static final Color SNOW = CardDraw.hex("#E8EEFF");
    private static final Color GROUND = CardDraw.hex("#0E1733");
    private static final Color TRAIL = CardDraw.hex("#8FA3D9");
    private static final Color TEXT = Color.WHITE;
    private static final Color MUTED = CardDraw.hex("#C3CDEB");

    private static final Style NAME = new Style(Family.GROTESK, 900, 30);
    private static final Style HANDLE = new Style(Family.GROTESK, 500, 16);
    private static final Style PILL = new Style(Family.GROTESK, 700, 17);
    private static final Style CAPTION = new Style(Family.GROTESK, 500, 16);
    private static final Style CAPTION_STRONG = new Style(Family.GROTESK, 700, 16);
    private static final Style SIGN = new Style(Family.GROTESK, 700, 14);
    private static final Style FLAG = new Style(Family.GROTESK, 700, 17);
    private static final Style INITIAL = new Style(Family.GROTESK, 900, 28);

    /** 산길: 출발 표지판 → 정상 */
    private static final double[][] PATH = {{120, 236}, {300, 240}, {470, 262}, {800, 96}};
    /** 별 (x, y, 반지름) */
    private static final double[][] STARS = {
            {548, 40, 2}, {590, 96, 1.5}, {704, 34, 1.5}, {742, 92, 2},
            {880, 44, 2}, {906, 112, 1.5}, {486, 112, 1.5}, {436, 150, 2}
    };
    /** 글자가 달(왼쪽 끝 x = 618)을 가리지 않도록 윗줄이 넘지 않을 오른쪽 한계 */
    private static final float ROW_RIGHT = 604;

    @Override
    public void paint(Graphics2D g, CardData data) {
        Color accent = data.accent();
        Stroke oldStroke = g.getStroke();
        CardDraw.fillRect(g, 0, 0, CardDraw.WIDTH, CardDraw.HEIGHT, SKY);

        // 달과 별
        dot(g, 640, 60, 22, MOON);
        dot(g, 632, 54, 5, CRATER);
        dot(g, 648, 68, 3, CRATER);
        for (double[] star : STARS) {
            dot(g, star[0], star[1], star[2], STAR);
        }

        // 산
        polygon(g, RANGE, 0, 206, 120, 160, 230, 196, 380, 150, 480, 190, 560, 160, 660, 204, 934, 172, 934, 282, 0, 282);
        polygon(g, PEAK_LIGHT, 430, 282, 800, 96, 934, 180, 934, 282);
        polygon(g, PEAK_SHADE, 800, 96, 934, 180, 934, 282, 760, 282);
        polygon(g, SNOW, 800, 96, 763, 115, 782, 113, 796, 125, 810, 113, 824, 123, 834, 117);
        polygon(g, GROUND, 0, 244, 200, 230, 430, 252, 700, 240, 934, 254, 934, 282, 0, 282);

        // 산길: 점선 전체 + 지금까지 온 만큼 강조 색
        double[] marker = pointAt(data.progress());
        g.setColor(TRAIL);
        g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[]{2f, 11f}, 0f));
        g.draw(trail(1.0));
        if (data.progress() > 0) {
            g.setColor(accent);
            g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(trail(data.progress()));
        }

        // 출발 표지판 (현재 레벨)
        g.setColor(STAR);
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(120, 236, 120, 210));
        String from = "LV " + data.level();
        float fromWidth = CardText.width(g, from, SIGN);
        float signWidth = Math.max(60, fromWidth + 16);
        CardDraw.fillRound(g, 120 - signWidth / 2f, 190, signWidth, 24, 5, STAR);
        CardText.drawBaseline(g, from, 120 - fromWidth / 2f, 207, SIGN, SKY);

        // 정상의 깃발 (다음 레벨)
        g.setColor(TEXT);
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(800, 96, 800, 56));
        polygon(g, accent, 800, 56, 838, 66, 800, 76);
        CardText.drawBaseline(g, "LV " + (data.level() + 1), 846, 72, FLAG, TEXT);

        // 현재 위치
        Ellipse2D dot = new Ellipse2D.Double(marker[0] - 12, marker[1] - 12, 24, 24);
        g.setColor(accent);
        g.fill(dot);
        g.setColor(TEXT);
        g.setStroke(new BasicStroke(4f));
        g.draw(dot);
        g.setStroke(oldStroke);

        paintText(g, data, accent);
    }

    private static void paintText(Graphics2D g, CardData data, Color accent) {
        float left = 40;
        float top = 30;
        float rowCenter = top + 32;
        CardDraw.avatar(g, data, left, top, 64, 32, accent, SKY, INITIAL);

        // 알약 두 개의 너비를 먼저 재서 이름이 쓸 수 있는 너비를 정한다.
        String levelLabel = "LV ";
        String level = String.valueOf(data.level());
        String rank = "RANK " + data.rankText();
        float levelPill = CardText.width(g, levelLabel + level, PILL) + 32;
        float rankPill = CardText.width(g, rank, PILL) + 32;
        float nameLeft = left + 64 + 16;
        float nameMax = ROW_RIGHT - nameLeft - 28 - levelPill - 10 - rankPill;

        String name = CardText.ellipsize(g, data.displayName(), NAME, nameMax);
        String handle = data.handle().isEmpty() ? "" : CardText.ellipsize(g, data.handle(), HANDLE, nameMax);
        float nameHeight = 30 * 1.15f;
        float blockHeight = handle.isEmpty() ? nameHeight : nameHeight + 2 + CardText.lineHeightPx(g, HANDLE, CardText.NORMAL);
        float blockTop = rowCenter - blockHeight / 2f;
        float blockWidth = CardText.draw(g, name, nameLeft, blockTop, 1.15f, NAME, TEXT);
        if (!handle.isEmpty()) {
            blockWidth = Math.max(blockWidth, CardText.draw(g, handle, nameLeft, blockTop + nameHeight + 2, CardText.NORMAL, HANDLE, MUTED));
        }

        // 알약: LV · RANK
        float pillHeight = CardText.lineHeightPx(g, PILL, CardText.NORMAL) + 14;
        float pillTop = rowCenter - pillHeight / 2f;
        float x = nameLeft + blockWidth + 28;
        CardDraw.fillRound(g, x, pillTop, levelPill, pillHeight, pillHeight / 2f, GROUND);
        float labelWidth = CardText.draw(g, levelLabel, x + 16, pillTop + 7, CardText.NORMAL, PILL, TEXT);
        CardText.draw(g, level, x + 16 + labelWidth, pillTop + 7, CardText.NORMAL, PILL, accent);
        x += levelPill + 10;
        CardDraw.fillRound(g, x, pillTop, rankPill, pillHeight, pillHeight / 2f, GROUND);
        CardText.draw(g, rank, x + 16, pillTop + 7, CardText.NORMAL, PILL, TEXT);

        // 둘째 줄: XP
        float captionTop = top + 64 + 14;
        float width = CardText.draw(g, CardData.number(data.xp()), left, captionTop, CardText.NORMAL, CAPTION_STRONG, TEXT);
        CardText.draw(g, " / " + CardData.number(data.required()) + " XP · 정상까지 " + CardData.number(data.remaining()) + " XP",
                left + width, captionTop, CardText.NORMAL, CAPTION, MUTED);
    }

    // ------------------------------------------------------------------ 산길 계산

    private static double totalLength() {
        double total = 0;
        for (int i = 1; i < PATH.length; i++) {
            total += Math.hypot(PATH[i][0] - PATH[i - 1][0], PATH[i][1] - PATH[i - 1][1]);
        }
        return total;
    }

    /** 산길을 따라 {@code progress}(0 ~ 1)만큼 간 곳의 좌표 */
    private static double[] pointAt(double progress) {
        double left = totalLength() * Math.max(0, Math.min(1, progress));
        for (int i = 1; i < PATH.length; i++) {
            double length = Math.hypot(PATH[i][0] - PATH[i - 1][0], PATH[i][1] - PATH[i - 1][1]);
            if (left <= length || i == PATH.length - 1) {
                double t = Math.min(1, left / length);
                return new double[]{
                        PATH[i - 1][0] + (PATH[i][0] - PATH[i - 1][0]) * t,
                        PATH[i - 1][1] + (PATH[i][1] - PATH[i - 1][1]) * t
                };
            }
            left -= length;
        }
        return PATH[0];
    }

    /** 출발점에서 {@code progress}만큼 간 곳까지의 길 */
    private static Path2D trail(double progress) {
        double left = totalLength() * Math.max(0, Math.min(1, progress));
        Path2D path = new Path2D.Double();
        path.moveTo(PATH[0][0], PATH[0][1]);
        for (int i = 1; i < PATH.length; i++) {
            double length = Math.hypot(PATH[i][0] - PATH[i - 1][0], PATH[i][1] - PATH[i - 1][1]);
            if (left < length) {
                double t = left / length;
                path.lineTo(PATH[i - 1][0] + (PATH[i][0] - PATH[i - 1][0]) * t, PATH[i - 1][1] + (PATH[i][1] - PATH[i - 1][1]) * t);
                break;
            }
            path.lineTo(PATH[i][0], PATH[i][1]);
            left -= length;
        }
        return path;
    }

    // ------------------------------------------------------------------ 도형

    private static void dot(Graphics2D g, double cx, double cy, double r, Color color) {
        CardDraw.fillCircle(g, cx - r, cy - r, r * 2, color);
    }

    /** x, y를 번갈아 받은 꼭짓점으로 다각형을 채웁니다. */
    private static void polygon(Graphics2D g, Color color, double... points) {
        Path2D path = new Path2D.Double();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            path.lineTo(points[i], points[i + 1]);
        }
        path.closePath();
        g.setColor(color);
        g.fill(path);
    }
}
