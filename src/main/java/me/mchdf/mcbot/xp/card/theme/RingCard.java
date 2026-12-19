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
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;

/** 4 · 링 프로그레스. 아바타를 둘러싼 고리가 진행도를 보여 줍니다. */
public final class RingCard implements CardPainter {

    private static final Color BACKGROUND = CardDraw.hex("#0E1A2B");
    private static final Color TEXT = CardDraw.hex("#EEF3FA");
    private static final Color MUTED = CardDraw.hex("#9FB0C8");
    private static final Color RING_TRACK = CardDraw.hex("#1F3250");
    private static final Color AVATAR_BACKGROUND = CardDraw.hex("#1C2D45");
    private static final Color TILE = CardDraw.hex("#16263C");

    private static final Style NAME = new Style(Family.INTER, 700, 34);
    private static final Style HANDLE = new Style(Family.INTER, 400, 17);
    private static final Style LABEL = new Style(Family.INTER, 600, 13, 0.08f);
    private static final Style VALUE = new Style(Family.INTER, 800, 30);
    private static final Style CAPTION = new Style(Family.INTER, 400, 16);
    private static final Style CAPTION_STRONG = new Style(Family.INTER, 600, 16);
    private static final Style INITIAL = new Style(Family.INTER, 700, 58);

    @Override
    public void paint(Graphics2D g, CardData data) {
        Color accent = data.accent();
        CardDraw.fillRect(g, 0, 0, CardDraw.WIDTH, CardDraw.HEIGHT, BACKGROUND);

        // 고리 (184px 상자, 반지름 84, 굵기 10). 12시에서 시작해 시계 방향으로 찬다.
        float ringLeft = 44;
        float ringTop = (CardDraw.HEIGHT - 184) / 2f;
        Stroke oldStroke = g.getStroke();
        g.setStroke(new BasicStroke(10f));
        g.setColor(RING_TRACK);
        g.draw(new Ellipse2D.Double(ringLeft + 8, ringTop + 8, 168, 168));
        if (data.progress() > 0) {
            g.setStroke(new BasicStroke(10f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(accent);
            g.draw(new Arc2D.Double(ringLeft + 8, ringTop + 8, 168, 168, 90, -360 * data.progress(), Arc2D.OPEN));
        }
        g.setStroke(oldStroke);

        // 아바타 (고리 안쪽 140px 원)
        CardDraw.avatar(g, data, ringLeft + 22, ringTop + 22, 140, 70, AVATAR_BACKGROUND, accent, INITIAL);

        // 오른쪽 단: 이름 줄 + 16 + 칸 3개 + 16 + 설명 줄을 세로 가운데에 둔다.
        float left = ringLeft + 184 + 40;
        float right = CardDraw.WIDTH - 44;
        float nameHeight = 34 * 1.1f;
        float tileHeight = 28 + CardText.lineHeightPx(g, LABEL, CardText.NORMAL) + 4 + 30 * 1.1f;
        float captionHeight = CardText.lineHeightPx(g, CAPTION, CardText.NORMAL);
        float top = (CardDraw.HEIGHT - (nameHeight + 16 + tileHeight + 16 + captionHeight)) / 2f;

        // 이름 · 사용자명 (같은 기준선). 사용자명은 줄의 45%까지만 쓰고 나머지는 이름이 쓴다.
        float rowWidth = right - left;
        float baseline = CardText.baseline(g, NAME, top, 1.1f);
        String handle = CardText.ellipsize(g, data.handle(), HANDLE, rowWidth * 0.45f);
        float handleWidth = handle.isEmpty() ? 0 : 12 + CardText.width(g, handle, HANDLE);
        String name = CardText.ellipsize(g, data.displayName(), NAME, rowWidth - handleWidth);
        float nameWidth = CardText.drawBaseline(g, name, left, baseline, NAME, TEXT);
        if (!handle.isEmpty()) {
            CardText.drawBaseline(g, handle, left + nameWidth + 12, baseline, HANDLE, MUTED);
        }

        // LEVEL · RANK · XP 칸
        float tileTop = top + nameHeight + 16;
        float tileWidth = (rowWidth - 24) / 3f;
        tile(g, "LEVEL", String.valueOf(data.level()), left, tileTop, tileWidth, tileHeight, accent);
        tile(g, "RANK", data.rankText(), left + tileWidth + 12, tileTop, tileWidth, tileHeight, TEXT);
        tile(g, "XP", CardData.number(data.xp()), left + (tileWidth + 12) * 2, tileTop, tileWidth, tileHeight, TEXT);

        // 설명
        float captionTop = tileTop + tileHeight + 16;
        float cursor = left;
        cursor += CardText.draw(g, "다음 레벨까지 ", cursor, captionTop, CardText.NORMAL, CAPTION, MUTED);
        cursor += CardText.draw(g, CardData.number(data.remaining()) + " XP", cursor, captionTop, CardText.NORMAL, CAPTION_STRONG, TEXT);
        CardText.draw(g, " · " + data.percentText() + " 달성", cursor, captionTop, CardText.NORMAL, CAPTION, MUTED);
    }

    private static void tile(Graphics2D g, String label, String value, float x, float top, float width, float height, Color valueColor) {
        CardDraw.fillRound(g, x, top, width, height, 14, TILE);
        CardText.draw(g, label, x + 20, top + 14, CardText.NORMAL, LABEL, MUTED);
        // 값이 칸보다 길면 글자를 줄인다.
        Style style = VALUE;
        while (style.size() > 14 && CardText.width(g, value, style) > width - 40) {
            style = style.size(style.size() - 1);
        }
        float valueTop = top + 14 + CardText.lineHeightPx(g, LABEL, CardText.NORMAL) + 4;
        // 줄어든 글자도 원래 기준선에 맞춘다.
        CardText.drawBaseline(g, value, x + 20, CardText.baseline(g, VALUE, valueTop, 1.1f), style, valueColor);
    }
}
