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
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.util.Locale;

/** 10 · 보딩 패스: 현재 레벨에서 다음 레벨로 가는 탑승권 */
public final class BoardingCard implements CardPainter {

    private static final Color PAPER = CardDraw.hex("#F6F3EC");
    private static final Color INK = CardDraw.hex("#1B2430");
    private static final Color MUTED = CardDraw.hex("#5C6573");
    private static final Color LINE = CardDraw.hex("#D8D2C4");
    private static final Color TEAR = CardDraw.hex("#A9A294");

    private static final Style HEADER = new Style(Family.GROTESK, 700, 15, 0.16f);
    private static final Style LABEL = new Style(Family.GROTESK, 700, 12, 0.14f);
    private static final Style LEVEL = new Style(Family.GROTESK, 700, 54, -0.03f);
    private static final Style PROGRESS = new Style(Family.GROTESK, 700, 14);
    private static final Style PASSENGER = new Style(Family.GROTESK, 900, 22);
    private static final Style HANDLE = new Style(Family.GROTESK, 500, 15);
    private static final Style FIGURE = new Style(Family.MONO, 700, 22);
    private static final Style STUB_LEVEL = new Style(Family.GROTESK, 700, 84, -0.05f);
    private static final Style STUB_CODE = new Style(Family.MONO, 500, 13, 0.08f);

    /** 절취선(3px) 왼쪽이 본권, 오른쪽이 보관용 반쪽 */
    private static final float STUB_WIDTH = 210;
    private static final float MAIN_WIDTH = CardDraw.WIDTH - STUB_WIDTH - 3;
    private static final float STUB_LEFT = MAIN_WIDTH + 3;
    private static final float HEADER_HEIGHT = 50;
    private static final float LEFT = 36;
    private static final float RIGHT = MAIN_WIDTH - 36;
    /** "LV n"이 이보다 넓어지면 글자를 줄여 가운데 진행 칸을 지킵니다. */
    private static final float LEVEL_MAX_WIDTH = 180;

    /** 바코드 한 주기(16px) 안의 검은 줄: 시작, 너비 */
    private static final float[][] BARCODE = {{0, 3}, {5, 1}, {10, 4}};

    @Override
    public void paint(Graphics2D g, CardData data) {
        Color accent = data.accent();
        Stroke oldStroke = g.getStroke();
        CardDraw.fillRect(g, 0, 0, CardDraw.WIDTH, CardDraw.HEIGHT, PAPER);

        paintMain(g, data, accent);

        // 절취선
        g.setColor(TEAR);
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{7f, 5f}, 0f));
        g.draw(new Line2D.Float(MAIN_WIDTH + 1.5f, 0, MAIN_WIDTH + 1.5f, CardDraw.HEIGHT));
        g.setStroke(oldStroke);

        paintStub(g, data, accent);
    }

    private static void paintMain(Graphics2D g, CardData data, Color accent) {
        // 머리띠
        CardDraw.fillRect(g, 0, 0, MAIN_WIDTH, HEADER_HEIGHT, accent);
        float headerTop = (HEADER_HEIGHT - CardText.lineHeightPx(g, HEADER, CardText.NORMAL)) / 2f;
        CardText.draw(g, "BOARDING PASS", LEFT, headerTop, CardText.NORMAL, HEADER, Color.WHITE);
        CardText.drawRight(g, "XP LINE", RIGHT, headerTop, CardText.NORMAL, HEADER, Color.WHITE);

        float labelHeight = CardText.lineHeightPx(g, LABEL, CardText.NORMAL);

        // 첫 줄: FROM ─ 진행 ─ TO
        float rowTop = HEADER_HEIGHT + 24;
        String from = "LV " + data.level();
        String to = "LV " + (data.level() + 1);
        // 두 레벨은 같은 크기로 줄인다 (더 긴 쪽 기준).
        Style levelStyle = fit(g, to, LEVEL, LEVEL_MAX_WIDTH, 24);
        float levelBaseline = CardText.baseline(g, LEVEL, rowTop + labelHeight + 4, 0.95f);

        CardText.draw(g, "FROM", LEFT, rowTop, CardText.NORMAL, LABEL, MUTED);
        float fromWidth = Math.max(CardText.width(g, "FROM", LABEL),
                CardText.drawBaseline(g, from, LEFT, levelBaseline, levelStyle, INK));

        CardText.drawRight(g, "TO", RIGHT, rowTop, CardText.NORMAL, LABEL, MUTED);
        float toWidth = CardText.width(g, to, levelStyle);
        CardText.drawBaseline(g, to, RIGHT - toWidth, levelBaseline, levelStyle, accent);

        float midLeft = LEFT + fromWidth + 24;
        float midRight = RIGHT - toWidth - 24;
        float midWidth = midRight - midLeft;
        float lineTop = rowTop + 14 + 13;
        CardDraw.fillRound(g, midLeft, lineTop, midWidth, 4, 2, LINE);
        // 비행기 원(지름 30)이 양쪽 레벨 글자를 덮지 않도록 선 안쪽에만 둔다.
        float planeX = midLeft + 15 + (midWidth - 30) * (float) data.progress();
        if (data.progress() > 0) {
            CardDraw.fillRound(g, midLeft, lineTop, planeX - midLeft, 4, 2, accent);
        }
        CardDraw.fillCircle(g, planeX - 15, lineTop + 2 - 15, 30, accent);
        plane(g, planeX, lineTop + 2);

        String progress = data.percentText() + " 진행 · 다음 레벨까지 " + CardData.number(data.remaining()) + " XP";
        Style progressStyle = fit(g, progress, PROGRESS, midWidth, 10);
        // 글자를 줄여도 원래 줄 상자의 가운데에 오게 한다.
        float progressTop = rowTop + 14 + 30 + 8
                + (CardText.lineHeightPx(g, PROGRESS, CardText.NORMAL) - CardText.lineHeightPx(g, progressStyle, CardText.NORMAL)) / 2f;
        CardText.drawCenter(g, CardText.ellipsize(g, progress, progressStyle, midWidth), midLeft + midWidth / 2f,
                progressTop, CardText.NORMAL, progressStyle, MUTED);

        // 둘째 줄: PASSENGER · RANK · XP (카드 아래쪽에 붙임)
        float valueHeight = 22 * 1.2f;
        float lineY = CardDraw.HEIGHT - 26 - (2 + 14 + labelHeight + 4 + valueHeight);
        CardDraw.fillRect(g, LEFT, lineY, RIGHT - LEFT, 2, INK);
        float labelTop = lineY + 2 + 14;
        float valueTop = labelTop + labelHeight + 4;

        String xp = CardData.number(data.xp()) + " / " + CardData.number(data.required());
        float xpLeft = RIGHT - Math.max(CardText.width(g, "XP", LABEL), CardText.width(g, xp, FIGURE));
        CardText.draw(g, "XP", xpLeft, labelTop, CardText.NORMAL, LABEL, MUTED);
        CardText.draw(g, xp, xpLeft, valueTop, 1.2f, FIGURE, INK);

        String rank = data.rankText();
        float rankLeft = xpLeft - 36 - Math.max(CardText.width(g, "RANK", LABEL), CardText.width(g, rank, FIGURE));
        CardText.draw(g, "RANK", rankLeft, labelTop, CardText.NORMAL, LABEL, MUTED);
        CardText.draw(g, rank, rankLeft, valueTop, 1.2f, FIGURE, INK);

        // 이름과 사용자명은 같은 기준선에. 자리가 모자라면 사용자명부터 줄이거나 뺀다.
        float passengerWidth = rankLeft - 36 - LEFT;
        CardText.draw(g, "PASSENGER", LEFT, labelTop, CardText.NORMAL, LABEL, MUTED);
        String handle = data.handle();
        float space = CardText.width(g, " ", PASSENGER);
        String name = CardText.ellipsize(g, data.displayName(), PASSENGER,
                handle.isEmpty() ? passengerWidth : Math.max(passengerWidth * 0.6f, passengerWidth - space - CardText.width(g, handle, HANDLE)));
        float nameBaseline = CardText.baseline(g, PASSENGER, valueTop, 1.2f);
        float nameWidth = CardText.drawBaseline(g, name, LEFT, nameBaseline, PASSENGER, INK);
        float handleWidth = passengerWidth - nameWidth - space;
        if (!handle.isEmpty() && handleWidth >= 48) {
            CardText.drawBaseline(g, CardText.ellipsize(g, handle, HANDLE, handleWidth), LEFT + nameWidth + space, nameBaseline, HANDLE, MUTED);
        }
    }

    private static void paintStub(Graphics2D g, CardData data, Color accent) {
        float center = STUB_LEFT + STUB_WIDTH / 2f;
        float inner = STUB_WIDTH - 48;

        CardDraw.fillRect(g, STUB_LEFT, 0, STUB_WIDTH, HEADER_HEIGHT, accent);
        float headerTop = (HEADER_HEIGHT - CardText.lineHeightPx(g, HEADER, CardText.NORMAL)) / 2f;
        CardText.drawCenter(g, "LEVEL", center, headerTop, CardText.NORMAL, HEADER, Color.WHITE);

        // 큰 레벨 숫자: 넓어지면 줄이되, 원래 줄 상자의 가운데에 둔다.
        float top = HEADER_HEIGHT + 20;
        float levelBox = 84 * 0.9f;
        String level = String.valueOf(data.level());
        Style levelStyle = fit(g, level, STUB_LEVEL, inner, 28);
        CardText.drawCenter(g, level, center, top + (levelBox - levelStyle.size() * 0.9f) / 2f, 0.9f, levelStyle, INK);

        // 맨 아래 코드: 사용자명 · R순위
        float codeHeight = CardText.lineHeightPx(g, STUB_CODE, CardText.NORMAL);
        float codeTop = CardDraw.HEIGHT - 22 - codeHeight;
        String who = data.username() == null || data.username().isBlank() ? data.displayName() : data.username();
        String suffix = " · R" + (data.rank() > 0 ? String.format(Locale.ROOT, "%03d", data.rank()) : "---");
        String code = CardText.ellipsize(g, who.strip().toUpperCase(Locale.ROOT), STUB_CODE, inner - CardText.width(g, suffix, STUB_CODE)) + suffix;
        CardText.drawCenter(g, code, center, codeTop, CardText.NORMAL, STUB_CODE, MUTED);

        // 바코드: 숫자와 코드 사이 한가운데
        float barcodeTop = top + levelBox + (codeTop - (top + levelBox) - 46) / 2f;
        float barcodeLeft = STUB_LEFT + 24;
        Shape oldClip = g.getClip();
        g.clip(new java.awt.geom.Rectangle2D.Float(barcodeLeft, barcodeTop, inner, 46));
        for (float x = 0; x < inner; x += 16) {
            for (float[] stripe : BARCODE) {
                CardDraw.fillRect(g, barcodeLeft + x + stripe[0], barcodeTop, stripe[1], 46, INK);
            }
        }
        g.setClip(oldClip);
    }

    /** 오른쪽을 보는 흰 비행기 (18px)를 ({@code cx}, {@code cy})에 그립니다. */
    private static void plane(Graphics2D g, float cx, float cy) {
        // 24 × 24 기준으로 위를 보는 비행기
        Path2D path = new Path2D.Double();
        path.moveTo(21, 16);
        path.lineTo(21, 14);
        path.lineTo(13, 9);
        path.lineTo(13, 3.5);
        path.curveTo(13, 2.67, 12.33, 2, 11.5, 2);
        path.curveTo(10.67, 2, 10, 2.67, 10, 3.5);
        path.lineTo(10, 9);
        path.lineTo(2, 14);
        path.lineTo(2, 16);
        path.lineTo(10, 13.5);
        path.lineTo(10, 19);
        path.lineTo(8, 20.5);
        path.lineTo(8, 22);
        path.lineTo(11.5, 21);
        path.lineTo(15, 22);
        path.lineTo(15, 20.5);
        path.lineTo(13, 19);
        path.lineTo(13, 13.5);
        path.closePath();

        AffineTransform transform = new AffineTransform();
        transform.translate(cx, cy);
        transform.rotate(Math.PI / 2);
        transform.scale(18 / 24.0, 18 / 24.0);
        transform.translate(-12, -12);
        g.setColor(Color.WHITE);
        g.fill(transform.createTransformedShape(path));
    }

    /** {@code maxWidth}에 들어갈 때까지 글자 크기를 1px씩 줄입니다. */
    private static Style fit(Graphics2D g, String text, Style style, float maxWidth, float minSize) {
        Style current = style;
        while (current.size() > minSize && CardText.width(g, text, current) > maxWidth) {
            current = current.size(current.size() - 1);
        }
        return current;
    }
}
