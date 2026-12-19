package me.mchdf.mcbot.xp.card.theme;

import me.mchdf.mcbot.xp.card.CardData;
import me.mchdf.mcbot.xp.card.CardDraw;
import me.mchdf.mcbot.xp.card.CardFonts.Family;
import me.mchdf.mcbot.xp.card.CardPainter;
import me.mchdf.mcbot.xp.card.CardText;
import me.mchdf.mcbot.xp.card.CardText.Style;

import java.awt.Color;
import java.awt.Graphics2D;

/** 1 · 미니멀 다크 */
public final class DarkCard implements CardPainter {

    private static final Color BACKGROUND = CardDraw.hex("#1E1F24");
    private static final Color TEXT = CardDraw.hex("#F2F3F5");
    private static final Color MUTED = CardDraw.hex("#A3A6AD");
    private static final Color TRACK = CardDraw.hex("#2E3038");

    private static final Style NAME = new Style(Family.INTER, 700, 36);
    private static final Style HANDLE = new Style(Family.INTER, 400, 18);
    private static final Style LABEL = new Style(Family.INTER, 600, 15, 0.08f);
    private static final Style VALUE = new Style(Family.INTER, 800, 44);
    private static final Style CAPTION = new Style(Family.INTER, 400, 16);
    private static final Style CAPTION_STRONG = new Style(Family.INTER, 600, 16);
    private static final Style INITIAL = new Style(Family.INTER, 700, 72);

    @Override
    public void paint(Graphics2D g, CardData data) {
        Color accent = data.accent();
        CardDraw.fillRect(g, 0, 0, CardDraw.WIDTH, CardDraw.HEIGHT, BACKGROUND);

        // 아바타 (176px 원, 세로 가운데)
        CardDraw.avatar(g, data, 48, 53, 176, 88, accent, BACKGROUND, INITIAL);

        // 오른쪽 단: x 264 ~ 886. 위 블록 + 간격 32 + 아래 블록(20 + 12 + 줄 높이)을 세로 가운데에 둔다.
        float left = 264;
        float right = 886;
        float handleHeight = CardText.lineHeightPx(g, HANDLE, CardText.NORMAL);
        float captionHeight = CardText.lineHeightPx(g, CAPTION, CardText.NORMAL);
        float nameHeight = 36 * 1.1f;
        float topBlock = nameHeight + 6 + handleHeight;
        float total = topBlock + 32 + 20 + 12 + captionHeight;
        float top = (CardDraw.HEIGHT - total) / 2f;

        // RANK · LEVEL (오른쪽 정렬, 위 블록의 아래쪽에 맞춤)
        float valueTop = top + topBlock - 44;
        String level = String.valueOf(data.level());
        float cursor = right;
        cursor -= CardText.drawRight(g, level, cursor, valueTop, 1f, VALUE, accent);
        cursor -= 8;
        cursor -= labelBeside(g, "LEVEL", cursor, valueTop);
        cursor -= 28;
        cursor -= CardText.drawRight(g, data.rankText(), cursor, valueTop, 1f, VALUE, TEXT);
        cursor -= 8;
        cursor -= labelBeside(g, "RANK", cursor, valueTop);

        // 이름 · 사용자명
        float nameWidth = cursor - 24 - left;
        CardText.draw(g, CardText.ellipsize(g, data.displayName(), NAME, nameWidth), left, top, 1.1f, NAME, TEXT);
        CardText.draw(g, CardText.ellipsize(g, data.handle(), HANDLE, nameWidth), left, top + nameHeight + 6, CardText.NORMAL, HANDLE, MUTED);

        // 진행 막대
        float barTop = top + topBlock + 32;
        CardDraw.bar(g, left, barTop, right - left, 20, 10, data.progress(), TRACK, accent);

        // 막대 아래 설명
        float captionTop = barTop + 20 + 12;
        CardText.draw(g, "다음 레벨까지 " + CardData.number(data.remaining()) + " XP", left, captionTop, CardText.NORMAL, CAPTION, MUTED);
        float end = right;
        end -= CardText.drawRight(g, " / " + CardData.number(data.required()) + " XP", end, captionTop, CardText.NORMAL, CAPTION, MUTED);
        CardText.drawRight(g, CardData.number(data.xp()), end, captionTop, CardText.NORMAL, CAPTION_STRONG, TEXT);
    }

    /** 큰 숫자 왼쪽에 기준선을 맞춰 작은 라벨을 그리고, 그린 길이를 돌려줍니다. */
    private static float labelBeside(Graphics2D g, String label, float right, float valueTop) {
        float baseline = CardText.baseline(g, VALUE, valueTop, 1f);
        float width = CardText.width(g, label, LABEL);
        CardText.drawBaseline(g, label, right - width, baseline, LABEL, MUTED);
        return width;
    }
}
