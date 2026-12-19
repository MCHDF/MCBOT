package me.mchdf.mcbot.xp.card.theme;

import me.mchdf.mcbot.xp.card.CardData;
import me.mchdf.mcbot.xp.card.CardDraw;
import me.mchdf.mcbot.xp.card.CardFonts.Family;
import me.mchdf.mcbot.xp.card.CardPainter;
import me.mchdf.mcbot.xp.card.CardText;
import me.mchdf.mcbot.xp.card.CardText.Style;

import java.awt.Color;
import java.awt.Graphics2D;

/** 9 · 마일스톤 트랙: 밝은 바탕에 눈금이 있는 진행 막대 */
public final class TrackCard implements CardPainter {

    private static final Color BACKGROUND = CardDraw.hex("#EEF1F6");
    private static final Color TEXT = CardDraw.hex("#151A24");
    private static final Color MUTED = CardDraw.hex("#556072");
    private static final Color TRACK = CardDraw.hex("#D3D9E4");

    private static final Style NAME = new Style(Family.INTER, 800, 32);
    private static final Style HANDLE = new Style(Family.INTER, 400, 16);
    private static final Style XP = new Style(Family.INTER, 800, 24);
    private static final Style XP_TOTAL = new Style(Family.INTER, 400, 18);
    private static final Style PILL = new Style(Family.INTER, 700, 17);
    private static final Style LEVEL = new Style(Family.INTER, 800, 24);
    private static final Style CAPTION = new Style(Family.INTER, 400, 15);
    private static final Style TICK = new Style(Family.INTER, 600, 14);
    private static final Style INITIAL = new Style(Family.INTER, 800, 32);

    private static final float LEFT = 48;
    private static final float RIGHT = CardDraw.WIDTH - 48;
    private static final float TOP = 36;
    private static final float BOTTOM = CardDraw.HEIGHT - 36;

    @Override
    public void paint(Graphics2D g, CardData data) {
        Color accent = data.accent();
        CardDraw.fillRect(g, 0, 0, CardDraw.WIDTH, CardDraw.HEIGHT, BACKGROUND);

        // 윗줄: 높이 72 (아바타), 세로 가운데 72
        float rowCenter = TOP + 36;
        CardDraw.avatar(g, data, LEFT, TOP, 72, 36, accent, Color.WHITE, INITIAL);

        // 오른쪽: RANK 알약, 그 왼쪽에 XP
        String rank = "RANK " + data.rankText();
        float pillWidth = CardText.width(g, rank, PILL) + 36;
        float pillHeight = CardText.lineHeightPx(g, PILL, CardText.NORMAL) + 16;
        float pillLeft = RIGHT - pillWidth;
        CardDraw.fillRound(g, pillLeft, rowCenter - pillHeight / 2f, pillWidth, pillHeight, pillHeight / 2f, TEXT);
        CardText.draw(g, rank, pillLeft + 18, rowCenter - pillHeight / 2f + 8, CardText.NORMAL, PILL, Color.WHITE);

        float xpHeight = CardText.lineHeightPx(g, XP, CardText.NORMAL);
        float xpBaseline = CardText.baseline(g, XP, rowCenter - xpHeight / 2f, CardText.NORMAL);
        String total = " / " + CardData.number(data.required()) + " XP";
        String xp = CardData.number(data.xp());
        float cursor = pillLeft - 16 - CardText.width(g, total, XP_TOTAL);
        CardText.drawBaseline(g, total, cursor, xpBaseline, XP_TOTAL, MUTED);
        cursor -= CardText.width(g, xp, XP);
        CardText.drawBaseline(g, xp, cursor, xpBaseline, XP, TEXT);

        // 이름 · 사용자명
        float nameLeft = LEFT + 72 + 18;
        float nameWidth = cursor - 24 - nameLeft;
        float nameHeight = 32 * 1.15f;
        String handle = data.handle();
        float blockHeight = handle.isEmpty() ? nameHeight : nameHeight + 2 + CardText.lineHeightPx(g, HANDLE, CardText.NORMAL);
        float blockTop = rowCenter - blockHeight / 2f;
        CardText.draw(g, CardText.ellipsize(g, data.displayName(), NAME, nameWidth), nameLeft, blockTop, 1.15f, NAME, TEXT);
        if (!handle.isEmpty()) {
            CardText.draw(g, CardText.ellipsize(g, handle, HANDLE, nameWidth), nameLeft, blockTop + nameHeight + 2, CardText.NORMAL, HANDLE, MUTED);
        }

        // 아래 묶음: 레벨 줄 + 트랙 + 눈금
        float levelHeight = CardText.lineHeightPx(g, LEVEL, CardText.NORMAL);
        float tickHeight = CardText.lineHeightPx(g, TICK, CardText.NORMAL);
        float blockTopY = BOTTOM - (levelHeight + 10 + 24 + 10 + tickHeight);

        // LV n ─ 남은 XP ─ LV n+1 (기준선 맞춤)
        float levelBaseline = CardText.baseline(g, LEVEL, blockTopY, CardText.NORMAL);
        String next = "LV " + (data.level() + 1);
        float fromWidth = CardText.drawBaseline(g, "LV " + data.level(), LEFT, levelBaseline, LEVEL, TEXT);
        float nextWidth = CardText.width(g, next, LEVEL);
        CardText.drawBaseline(g, next, RIGHT - nextWidth, levelBaseline, LEVEL, MUTED);
        String remain = "다음 레벨까지 " + CardData.number(data.remaining()) + " XP";
        float middle = (LEFT + fromWidth + RIGHT - nextWidth) / 2f;
        CardText.drawBaseline(g, remain, middle - CardText.width(g, remain, CAPTION) / 2f, levelBaseline, CAPTION, MUTED);

        // 트랙과 손잡이
        float trackTop = blockTopY + levelHeight + 10;
        float trackWidth = RIGHT - LEFT;
        CardDraw.bar(g, LEFT, trackTop + 6, trackWidth, 12, 6, data.progress(), TRACK, accent);
        // 손잡이가 트랙 양 끝 밖으로 나가지 않게 한다.
        double knobCenter = LEFT + Math.max(12, Math.min(trackWidth - 12, trackWidth * data.progress()));
        CardDraw.fillCircle(g, knobCenter - 12, trackTop, 24, accent);
        CardDraw.fillCircle(g, knobCenter - 6, trackTop + 6, 12, Color.WHITE);

        // 눈금: 0 · 25% · 50% · 75% · 100%
        float tickTop = trackTop + 24 + 10;
        for (int i = 0; i <= 4; i++) {
            String label = CardData.number(Math.round(data.required() * i / 4.0));
            float x = LEFT + trackWidth * i / 4f;
            if (i == 0) {
                CardText.draw(g, label, x, tickTop, CardText.NORMAL, TICK, MUTED);
            } else if (i == 4) {
                CardText.drawRight(g, label, x, tickTop, CardText.NORMAL, TICK, MUTED);
            } else {
                CardText.drawCenter(g, label, x, tickTop, CardText.NORMAL, TICK, MUTED);
            }
        }
    }
}
