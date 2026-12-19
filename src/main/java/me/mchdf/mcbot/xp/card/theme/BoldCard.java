package me.mchdf.mcbot.xp.card.theme;

import me.mchdf.mcbot.xp.card.CardData;
import me.mchdf.mcbot.xp.card.CardDraw;
import me.mchdf.mcbot.xp.card.CardFonts.Family;
import me.mchdf.mcbot.xp.card.CardPainter;
import me.mchdf.mcbot.xp.card.CardText;
import me.mchdf.mcbot.xp.card.CardText.Style;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** 2 · 볼드 블록. 프로필 배너가 있으면 흐리게 깔아 배경으로 씁니다. */
public final class BoldCard implements CardPainter {

    private static final Color INK = CardDraw.hex("#111111");

    private static final Style NAME = new Style(Family.GROTESK, 900, 40, -0.02f);
    private static final Style HANDLE = new Style(Family.GROTESK, 500, 18);
    private static final Style CAPTION = new Style(Family.GROTESK, 700, 18);
    private static final Style LABEL = new Style(Family.GROTESK, 700, 18, 0.12f);
    private static final Style LEVEL = new Style(Family.GROTESK, 700, 150, -0.05f);
    private static final Style INITIAL = new Style(Family.GROTESK, 900, 44);

    /** 배너 위에 덮는 강조 색의 불투명도. 어두운 배너에서도 검은 글자가 읽히게 합니다. */
    private static final double BANNER_TINT = 0.55;
    private static final int BANNER_BLUR = 6;

    @Override
    public void paint(Graphics2D g, CardData data) {
        Color accent = data.accent();
        background(g, data, accent);

        float left = 44;
        float top = 36;
        float bottom = CardDraw.HEIGHT - 36;
        float columnRight = CardDraw.WIDTH - 44;
        float columnLeft = columnRight - 220;
        float leftEnd = columnLeft - 40;

        // 아바타 (96px, 둥근 사각형)
        CardDraw.avatar(g, data, left, top, 96, 22, INK, accent, INITIAL);

        // 이름 · 사용자명 (아바타 옆, 세로 가운데)
        float textLeft = left + 96 + 24;
        float nameHeight = 40 * 1.1f;
        String handle = data.handle();
        float handleHeight = handle.isEmpty() ? 0 : 4 + CardText.lineHeightPx(g, HANDLE, CardText.NORMAL);
        float nameTop = top + (96 - nameHeight - handleHeight) / 2f;
        float nameWidth = leftEnd - textLeft;
        CardText.draw(g, CardText.ellipsize(g, data.displayName(), NAME, nameWidth), textLeft, nameTop, 1.1f, NAME, INK);
        if (!handle.isEmpty()) {
            CardText.draw(g, CardText.ellipsize(g, handle, HANDLE, nameWidth), textLeft, nameTop + nameHeight + 4, CardText.NORMAL, HANDLE, INK);
        }

        // 진행 막대 (테두리 3px 안쪽에 4px 띄우고 채움)
        float barTop = bottom - 32;
        float barWidth = leftEnd - left;
        CardDraw.strokeRound(g, left, barTop, barWidth, 32, 16, 3, INK);
        CardDraw.fillRound(g, left + 7, barTop + 7, (barWidth - 14) * data.progress(), 18, 10, INK);

        // 막대 위 설명
        float captionTop = barTop - 12 - CardText.lineHeightPx(g, CAPTION, CardText.NORMAL);
        CardText.draw(g, "XP " + CardData.number(data.xp()) + " / " + CardData.number(data.required()), left, captionTop, CardText.NORMAL, CAPTION, INK);
        CardText.drawRight(g, data.percentText(), leftEnd, captionTop, CardText.NORMAL, CAPTION, INK);

        // 오른쪽 단: LEVEL · 큰 숫자 · RANK (위아래로 고르게 벌림)
        float labelHeight = CardText.lineHeightPx(g, LABEL, CardText.NORMAL);
        float levelHeight = 150 * 0.85f;
        float pillHeight = CardText.lineHeightPx(g, CAPTION, CardText.NORMAL) + 16;
        float gap = (bottom - top - labelHeight - levelHeight - pillHeight) / 2f;

        CardText.drawRight(g, "LEVEL", columnRight, top, CardText.NORMAL, LABEL, INK);

        // 세 자리 이상이면 단 너비에 맞게 글자를 줄이고, 줄어든 만큼 세로 가운데로 내린다.
        String level = String.valueOf(data.level());
        Style levelStyle = fit(g, level, LEVEL, 220);
        float levelTop = top + labelHeight + gap + (levelHeight - levelStyle.size() * 0.85f) / 2f;
        CardText.drawRight(g, level, columnRight, levelTop, 0.85f, levelStyle, INK);

        String rank = "RANK " + data.rankText();
        float pillWidth = CardText.width(g, rank, CAPTION) + 36;
        float pillTop = bottom - pillHeight;
        CardDraw.fillRound(g, columnRight - pillWidth, pillTop, pillWidth, pillHeight, 999, INK);
        CardText.draw(g, rank, columnRight - pillWidth + 18, pillTop + 8, CardText.NORMAL, CAPTION, accent);
    }

    private static void background(Graphics2D g, CardData data, Color accent) {
        if (data.banner() == null) {
            CardDraw.fillRect(g, 0, 0, CardDraw.WIDTH, CardDraw.HEIGHT, accent);
            return;
        }
        BufferedImage banner = CardDraw.blur(CardDraw.cover(data.banner(), CardDraw.WIDTH, CardDraw.HEIGHT), BANNER_BLUR);
        g.drawImage(banner, 0, 0, null);
        CardDraw.fillRect(g, 0, 0, CardDraw.WIDTH, CardDraw.HEIGHT, CardDraw.alpha(accent, BANNER_TINT));
    }

    /** {@code maxWidth}에 들어갈 때까지 글자 크기를 줄입니다. */
    private static Style fit(Graphics2D g, String text, Style style, float maxWidth) {
        Style current = style;
        while (current.size() > 12 && CardText.width(g, text, current) > maxWidth) {
            current = current.size(current.size() - 2);
        }
        return current;
    }
}
