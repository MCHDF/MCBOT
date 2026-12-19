package me.mchdf.mcbot.xp.card.theme;

import me.mchdf.mcbot.xp.card.CardData;
import me.mchdf.mcbot.xp.card.CardDraw;
import me.mchdf.mcbot.xp.card.CardFonts.Family;
import me.mchdf.mcbot.xp.card.CardPainter;
import me.mchdf.mcbot.xp.card.CardText;
import me.mchdf.mcbot.xp.card.CardText.Style;

import java.awt.Color;
import java.awt.Graphics2D;

/** 6 · 풀 게이지: 카드 배경 전체가 진행 막대입니다. */
public final class GaugeCard implements CardPainter {

    private static final Color BACKGROUND = CardDraw.hex("#14161B");
    private static final Color PANEL = CardDraw.hex("#252935");
    private static final Color TEXT = CardDraw.hex("#F2F3F5");
    private static final Color MUTED = CardDraw.hex("#B4B8C2");
    private static final Color PILL_BORDER = CardDraw.hex("#3A3F4D");

    private static final Style NAME = new Style(Family.GROTESK, 900, 34);
    private static final Style HANDLE = new Style(Family.GROTESK, 500, 17);
    private static final Style PILL = new Style(Family.GROTESK, 700, 18);
    private static final Style PERCENT = new Style(Family.GROTESK, 700, 92, -0.04f);
    private static final Style XP = new Style(Family.GROTESK, 700, 20);
    private static final Style CAPTION = new Style(Family.GROTESK, 500, 15);
    private static final Style INITIAL = new Style(Family.GROTESK, 900, 38);

    private static final float LEFT = 48;
    private static final float RIGHT = CardDraw.WIDTH - 48;
    private static final float TOP = 36;
    private static final float BOTTOM = CardDraw.HEIGHT - 36;

    @Override
    public void paint(Graphics2D g, CardData data) {
        Color accent = data.accent();
        CardDraw.fillRect(g, 0, 0, CardDraw.WIDTH, CardDraw.HEIGHT, BACKGROUND);

        // 채워진 배경: 진행도만큼의 너비, 오른쪽 끝에 강조 색 선 4px
        double filled = CardDraw.WIDTH * data.progress();
        if (filled > 0) {
            CardDraw.fillRect(g, 0, 0, filled, CardDraw.HEIGHT, PANEL);
            double edge = Math.min(4, filled);
            CardDraw.fillRect(g, filled - edge, 0, edge, CardDraw.HEIGHT, accent);
        }

        // 윗줄: 높이 84 (아바타), 세로 가운데 78
        float rowCenter = TOP + 42;
        CardDraw.avatar(g, data, LEFT, TOP, 84, 42, accent, BACKGROUND, INITIAL);

        float cursor = RIGHT;
        cursor -= pill(g, "RANK " + data.rankText(), cursor, rowCenter);
        cursor -= 12;
        cursor -= pill(g, "LV " + data.level(), cursor, rowCenter);

        float nameLeft = LEFT + 84 + 20;
        float nameWidth = cursor - 24 - nameLeft;
        float nameHeight = 34 * 1.1f;
        String handle = data.handle();
        float blockHeight = handle.isEmpty() ? nameHeight : nameHeight + 4 + CardText.lineHeightPx(g, HANDLE, CardText.NORMAL);
        float blockTop = rowCenter - blockHeight / 2f;
        CardText.draw(g, CardText.ellipsize(g, data.displayName(), NAME, nameWidth), nameLeft, blockTop, 1.1f, NAME, TEXT);
        if (!handle.isEmpty()) {
            CardText.draw(g, CardText.ellipsize(g, handle, HANDLE, nameWidth), nameLeft, blockTop + nameHeight + 4, CardText.NORMAL, HANDLE, MUTED);
        }

        // 아랫줄 왼쪽: 큰 퍼센트
        CardText.draw(g, data.percentText(), LEFT, BOTTOM - 92 * 0.85f, 0.85f, PERCENT, accent);

        // 아랫줄 오른쪽: XP 상자
        String xpText = CardData.number(data.xp()) + " / " + CardData.number(data.required()) + " XP";
        String remainText = "다음 레벨까지 " + CardData.number(data.remaining()) + " XP";
        float xpHeight = CardText.lineHeightPx(g, XP, CardText.NORMAL);
        float captionHeight = CardText.lineHeightPx(g, CAPTION, CardText.NORMAL);
        float boxWidth = Math.max(CardText.width(g, xpText, XP), CardText.width(g, remainText, CAPTION)) + 32;
        float boxHeight = 10 + xpHeight + 4 + captionHeight + 10;
        float boxTop = BOTTOM - boxHeight;
        CardDraw.fillRound(g, RIGHT - boxWidth, boxTop, boxWidth, boxHeight, 12, BACKGROUND);
        CardText.drawRight(g, xpText, RIGHT - 16, boxTop + 10, CardText.NORMAL, XP, TEXT);
        CardText.drawRight(g, remainText, RIGHT - 16, boxTop + 10 + xpHeight + 4, CardText.NORMAL, CAPTION, MUTED);
    }

    /** 오른쪽 끝이 {@code right}, 세로 가운데가 {@code centerY}인 알약 모양 라벨을 그리고 너비를 돌려줍니다. */
    private static float pill(Graphics2D g, String text, float right, float centerY) {
        float lineHeight = CardText.lineHeightPx(g, PILL, CardText.NORMAL);
        float width = CardText.width(g, text, PILL) + 36 + 4;
        float height = lineHeight + 16 + 4;
        float x = right - width;
        float y = centerY - height / 2f;
        CardDraw.fillRound(g, x, y, width, height, height / 2f, BACKGROUND);
        CardDraw.strokeRound(g, x, y, width, height, height / 2f, 2, PILL_BORDER);
        CardText.draw(g, text, x + 20, y + 10, CardText.NORMAL, PILL, TEXT);
        return width;
    }
}
