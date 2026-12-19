package me.mchdf.mcbot.xp.card.theme;

import me.mchdf.mcbot.xp.card.CardData;
import me.mchdf.mcbot.xp.card.CardDraw;
import me.mchdf.mcbot.xp.card.CardFonts.Family;
import me.mchdf.mcbot.xp.card.CardPainter;
import me.mchdf.mcbot.xp.card.CardText;
import me.mchdf.mcbot.xp.card.CardText.Style;

import java.awt.Color;
import java.awt.Graphics2D;

/** 5 · 랭크 히어로. 강조 색 바탕에 순위를 크게 보여 줍니다. */
public final class HeroCard implements CardPainter {

    private static final Color TEXT = Color.WHITE;
    private static final Color SOFT = CardDraw.hex("#E6E0FF");

    private static final Style RANK_LABEL = new Style(Family.GROTESK, 700, 16, 0.14f);
    private static final Style RANK = new Style(Family.GROTESK, 700, 168, -0.06f);
    private static final Style NAME = new Style(Family.GROTESK, 900, 30);
    private static final Style HANDLE = new Style(Family.GROTESK, 500, 16);
    private static final Style LEVEL = new Style(Family.GROTESK, 700, 26);
    private static final Style CAPTION = new Style(Family.GROTESK, 500, 16);
    private static final Style INITIAL = new Style(Family.GROTESK, 900, 32);

    @Override
    public void paint(Graphics2D g, CardData data) {
        Color accent = data.accent();
        CardDraw.fillRect(g, 0, 0, CardDraw.WIDTH, CardDraw.HEIGHT, accent);

        // 왼쪽 단 (230px): SERVER RANK + 큰 순위, 세로 가운데
        float left = 48;
        float labelHeight = CardText.lineHeightPx(g, RANK_LABEL, CardText.NORMAL);
        float rankHeight = 168 * 0.85f;
        float leftTop = (CardDraw.HEIGHT - (labelHeight + 6 + rankHeight)) / 2f;
        CardText.draw(g, "SERVER RANK", left, leftTop, CardText.NORMAL, RANK_LABEL, SOFT);

        // 순위가 길면 단 너비에 맞게 글자를 줄이고, 줄어든 만큼 세로 가운데로 내린다.
        String rank = data.rankText();
        Style rankStyle = RANK;
        while (rankStyle.size() > 24 && CardText.width(g, rank, rankStyle) > 230) {
            rankStyle = rankStyle.size(rankStyle.size() - 2);
        }
        float rankTop = leftTop + labelHeight + 6 + (rankHeight - rankStyle.size() * 0.85f) / 2f;
        CardText.draw(g, rank, left, rankTop, 0.85f, rankStyle, TEXT);

        // 세로 구분선
        CardDraw.fillRect(g, left + 230 + 40, 40, 2, CardDraw.HEIGHT - 80, CardDraw.alpha(Color.WHITE, 0.35));

        // 오른쪽 단: 프로필 줄(72) + 22 + 레벨 줄 + 10 + 막대(16), 세로 가운데
        float columnLeft = left + 230 + 40 + 2 + 40;
        float right = CardDraw.WIDTH - 48;
        float levelHeight = CardText.lineHeightPx(g, LEVEL, CardText.NORMAL);
        float top = (CardDraw.HEIGHT - (72 + 22 + levelHeight + 10 + 16)) / 2f;

        // 아바타 (72px 원)
        CardDraw.avatar(g, data, columnLeft, top, 72, 36, Color.WHITE, accent, INITIAL);

        // 이름 · 사용자명 (아바타 옆, 세로 가운데)
        float textLeft = columnLeft + 72 + 18;
        float textWidth = right - textLeft;
        float nameHeight = 30 * 1.15f;
        String handle = data.handle();
        float handleHeight = handle.isEmpty() ? 0 : 2 + CardText.lineHeightPx(g, HANDLE, CardText.NORMAL);
        float nameTop = top + (72 - nameHeight - handleHeight) / 2f;
        CardText.draw(g, CardText.ellipsize(g, data.displayName(), NAME, textWidth), textLeft, nameTop, 1.15f, NAME, TEXT);
        if (!handle.isEmpty()) {
            CardText.draw(g, CardText.ellipsize(g, handle, HANDLE, textWidth), textLeft, nameTop + nameHeight + 2, CardText.NORMAL, HANDLE, SOFT);
        }

        // LEVEL + XP (같은 기준선)
        float levelTop = top + 72 + 22;
        float baseline = CardText.baseline(g, LEVEL, levelTop, CardText.NORMAL);
        CardText.drawBaseline(g, "LEVEL " + data.level(), columnLeft, baseline, LEVEL, TEXT);
        String xp = CardData.number(data.xp()) + " / " + CardData.number(data.required()) + " XP";
        CardText.drawBaseline(g, xp, right - CardText.width(g, xp, CAPTION), baseline, CAPTION, SOFT);

        // 진행 막대
        CardDraw.bar(g, columnLeft, levelTop + levelHeight + 10, right - columnLeft, 16, 8,
                data.progress(), CardDraw.alpha(Color.WHITE, 0.25), Color.WHITE);
    }
}
