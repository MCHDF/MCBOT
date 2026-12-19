package me.mchdf.mcbot.xp.card.theme;

import me.mchdf.mcbot.xp.card.CardData;
import me.mchdf.mcbot.xp.card.CardDraw;
import me.mchdf.mcbot.xp.card.CardFonts.Family;
import me.mchdf.mcbot.xp.card.CardPainter;
import me.mchdf.mcbot.xp.card.CardText;
import me.mchdf.mcbot.xp.card.CardText.Style;

import java.awt.Color;
import java.awt.Graphics2D;

/** 3 · 모노 라인. 모서리가 각진 흑백 카드이고, 진행도는 20칸으로 나눠 보여 줍니다. */
public final class MonoCard implements CardPainter {

    private static final Color PAPER = CardDraw.hex("#F3F1EC");
    private static final Color INK = CardDraw.hex("#161616");
    private static final Color MUTED = CardDraw.hex("#555555");

    private static final Style NAME = new Style(Family.MONO, 800, 34);
    private static final Style HANDLE = new Style(Family.MONO, 500, 16);
    private static final Style LABEL = new Style(Family.MONO, 500, 13, 0.1f);
    private static final Style VALUE = new Style(Family.MONO, 800, 32);
    private static final Style CAPTION = new Style(Family.MONO, 500, 15);
    private static final Style INITIAL = new Style(Family.MONO, 700, 48);

    private static final int SEGMENTS = 20;

    @Override
    public void paint(Graphics2D g, CardData data) {
        Color accent = data.accent();
        CardDraw.fillRect(g, 0, 0, CardDraw.WIDTH, CardDraw.HEIGHT, PAPER);
        CardDraw.strokeRound(g, 0, 0, CardDraw.WIDTH, CardDraw.HEIGHT, 0, 2, INK);

        // 테두리 2px + 안쪽 여백 32px 36px
        float left = 38;
        float right = CardDraw.WIDTH - 38;
        float top = 34;
        float bottom = CardDraw.HEIGHT - 34;

        // 아바타 (112px 원, 테두리만)
        CardDraw.avatar(g, data, left, top, 112, 56, PAPER, INK, INITIAL);
        CardDraw.strokeRound(g, left, top, 112, 112, 56, 2, INK);

        // LEVEL · RANK 상자 (오른쪽 정렬, 숫자가 길면 상자가 늘어남)
        float boxHeight = 4 + 20 + CardText.lineHeightPx(g, LABEL, CardText.NORMAL) + 4 + 32 * 1.1f;
        float boxTop = top + (112 - boxHeight) / 2f;
        String rank = data.rank() > 0 ? String.format("#%02d", data.rank()) : data.rankText();
        float cursor = right;
        cursor -= box(g, "RANK", rank, cursor, boxTop, boxHeight, true);
        cursor -= 12;
        cursor -= box(g, "LEVEL", String.valueOf(data.level()), cursor, boxTop, boxHeight, false);

        // 이름 · 사용자명 (아바타와 상자 사이, 세로 가운데)
        float textLeft = left + 112 + 28;
        float textWidth = cursor - 28 - textLeft;
        float nameHeight = 34 * 1.1f;
        String handle = data.handle();
        float handleHeight = handle.isEmpty() ? 0 : 8 + CardText.lineHeightPx(g, HANDLE, CardText.NORMAL);
        float nameTop = top + (112 - nameHeight - handleHeight) / 2f;
        CardText.draw(g, CardText.ellipsize(g, data.displayName(), NAME, textWidth), textLeft, nameTop, 1.1f, NAME, INK);
        if (!handle.isEmpty()) {
            CardText.draw(g, CardText.ellipsize(g, handle, HANDLE, textWidth), textLeft, nameTop + nameHeight + 8, CardText.NORMAL, HANDLE, MUTED);
        }

        // 아래 설명
        float captionTop = bottom - CardText.lineHeightPx(g, CAPTION, CardText.NORMAL);
        CardText.draw(g, "XP " + CardData.number(data.xp()) + " / " + CardData.number(data.required()), left, captionTop, CardText.NORMAL, CAPTION, INK);
        CardText.drawRight(g, data.percentText() + " → LV." + (data.level() + 1), right, captionTop, CardText.NORMAL, CAPTION, INK);

        // 진행 칸 20개
        float segmentTop = captionTop - 10 - 28;
        float segmentWidth = (right - left - 6 * (SEGMENTS - 1)) / SEGMENTS;
        int filled = (int) Math.round(data.progress() * SEGMENTS);
        for (int i = 0; i < SEGMENTS; i++) {
            float x = left + i * (segmentWidth + 6);
            if (i < filled) {
                CardDraw.fillRect(g, x, segmentTop, segmentWidth, 28, accent);
            }
            CardDraw.strokeRound(g, x, segmentTop, segmentWidth, 28, 0, 2, INK);
        }
    }

    /**
     * 라벨과 값이 든 상자를 오른쪽 끝이 {@code right}에 오도록 그리고, 상자 너비를 돌려줍니다.
     *
     * @param inverted 검은 바탕에 밝은 글자로 그릴지
     */
    private static float box(Graphics2D g, String label, String value, float right, float top, float height, boolean inverted) {
        float content = Math.max(96, Math.max(CardText.width(g, label, LABEL), CardText.width(g, value, VALUE)));
        float width = content + 36 + 4;
        float x = right - width;
        if (inverted) {
            CardDraw.fillRect(g, x, top, width, height, INK);
        } else {
            CardDraw.strokeRound(g, x, top, width, height, 0, 2, INK);
        }
        Color color = inverted ? PAPER : INK;
        float labelTop = top + 2 + 10;
        CardText.draw(g, label, x + 20, labelTop, CardText.NORMAL, LABEL, color);
        CardText.draw(g, value, x + 20, labelTop + CardText.lineHeightPx(g, LABEL, CardText.NORMAL) + 4, 1.1f, VALUE, color);
        return width;
    }
}
