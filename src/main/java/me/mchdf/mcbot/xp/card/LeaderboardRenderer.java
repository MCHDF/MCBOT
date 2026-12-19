package me.mchdf.mcbot.xp.card;

import me.mchdf.mcbot.xp.card.CardFonts.Family;
import me.mchdf.mcbot.xp.card.CardText.Style;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * 리더보드 이미지.
 * <p>
 * 1 · 2 · 3위는 각자 고른 테마의 XP 카드를 점점 작게(역계단) 그리고 오른쪽에 순위 칸을 둡니다.
 * 4위부터는 한 줄짜리 목록으로 그립니다.
 */
public final class LeaderboardRenderer {

    /**
     * 리더보드의 한 명.
     *
     * @param theme   이 유저의 카드 테마 (3위까지만 쓰임)
     * @param card    카드에 들어갈 값 (순위 포함)
     * @param totalXp 지금까지 모은 XP 합계
     */
    public record Entry(CardTheme theme, CardData card, long totalXp) {
    }

    private static final int WIDTH = 1234;
    private static final int PADDING = 40;
    private static final int RADIUS = 28;
    private static final int HEADER_HEIGHT = 44;
    private static final int SECTION_GAP = 24;
    private static final int CARD_GAP = 14;
    private static final int ROW_HEIGHT = 56;
    private static final int ROW_GAP = 8;
    /** 1 · 2 · 3위 카드의 크기 비율 */
    private static final double[] CARD_SCALES = {1.0, 0.88, 0.76};

    private static final Color BACKGROUND = CardDraw.hex("#131417");
    private static final Color TEXT = CardDraw.hex("#F2F3F5");
    private static final Color MUTED = CardDraw.hex("#A3A6AD");
    private static final Color ROW = CardDraw.hex("#1E1F24");
    private static final Color ROW_AVATAR = CardDraw.hex("#3A3D47");
    private static final Color[] MEDALS = {CardDraw.hex("#FFC857"), CardDraw.hex("#C9D3E0"), CardDraw.hex("#E3A983")};

    private static final Style TITLE = new Style(Family.INTER, 800, 34);
    private static final Style SUBTITLE = new Style(Family.INTER, 600, 17);
    private static final Style SIDE_RANK = new Style(Family.INTER, 800, 48);
    private static final Style SIDE_TOTAL = new Style(Family.INTER, 800, 30);
    private static final Style SIDE_UNIT = new Style(Family.INTER, 600, 15);
    private static final Style SIDE_GAP = new Style(Family.INTER, 600, 14);
    private static final Style ROW_RANK = new Style(Family.INTER, 800, 24);
    private static final Style ROW_INITIAL = new Style(Family.INTER, 700, 17);
    private static final Style ROW_NAME = new Style(Family.INTER, 700, 21);
    private static final Style ROW_LEVEL = new Style(Family.INTER, 600, 16);
    private static final Style ROW_TOTAL = new Style(Family.INTER, 800, 21);
    private static final Style ROW_UNIT = new Style(Family.INTER, 600, 14);
    private static final Style EMPTY = new Style(Family.INTER, 600, 20);

    private LeaderboardRenderer() {
    }

    /**
     * @param title   왼쪽 위 제목
     * @param entries 순위 순서대로 (1위부터)
     */
    public static BufferedImage render(String title, List<Entry> entries) {
        int cards = Math.min(CARD_SCALES.length, entries.size());
        int rows = entries.size() - cards;

        int height = PADDING + HEADER_HEIGHT;
        if (cards > 0) {
            height += SECTION_GAP;
            for (int i = 0; i < cards; i++) {
                height += (int) Math.round(CardDraw.HEIGHT * CARD_SCALES[i]) + (i > 0 ? CARD_GAP : 0);
            }
        }
        if (rows > 0) {
            height += SECTION_GAP + rows * ROW_HEIGHT + (rows - 1) * ROW_GAP;
        }
        if (entries.isEmpty()) {
            height += SECTION_GAP + ROW_HEIGHT;
        }
        height += PADDING;

        BufferedImage content = new BufferedImage(WIDTH, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = content.createGraphics();
        try {
            CardDraw.quality(g);
            // 모서리를 매끄럽게: 둥근 바탕을 먼저 그리고 나머지는 그 안쪽에만 그린다.
            CardDraw.fillRound(g, 0, 0, WIDTH, height, RADIUS, BACKGROUND);

            float y = PADDING;
            float subtitleWidth = CardText.width(g, "TOP " + entries.size(), SUBTITLE);
            float subtitleHeight = CardText.lineHeightPx(g, SUBTITLE, CardText.NORMAL);
            String shownTitle = CardText.ellipsize(g, title, TITLE, WIDTH - PADDING * 2 - subtitleWidth - 24);
            CardText.draw(g, shownTitle, PADDING, y + (HEADER_HEIGHT - 34 * 1.2f) / 2f, 1.2f, TITLE, TEXT);
            if (!entries.isEmpty()) {
                CardText.drawRight(g, "TOP " + entries.size(), WIDTH - PADDING, y + (HEADER_HEIGHT - subtitleHeight) / 2f,
                        CardText.NORMAL, SUBTITLE, MUTED);
            }
            y += HEADER_HEIGHT;

            if (entries.isEmpty()) {
                y += SECTION_GAP;
                CardText.drawCentered(g, "아직 순위에 오른 유저가 없어요", PADDING, y, WIDTH - PADDING * 2, ROW_HEIGHT, EMPTY, MUTED);
                return content;
            }

            y += SECTION_GAP;
            for (int i = 0; i < cards; i++) {
                if (i > 0) {
                    y += CARD_GAP;
                }
                Entry entry = entries.get(i);
                BufferedImage card = XPCardRenderer.card(entry.theme(), entry.card(), CARD_SCALES[i]);
                g.drawImage(card, PADDING, Math.round(y), null);
                side(g, entries, i, y, card.getHeight());
                y += card.getHeight();
            }

            if (rows > 0) {
                y += SECTION_GAP;
                for (int i = cards; i < entries.size(); i++) {
                    row(g, entries.get(i), y);
                    y += ROW_HEIGHT + ROW_GAP;
                }
            }
        } finally {
            g.dispose();
        }
        return content;
    }

    /** 카드 오른쪽의 순위 칸: 순위, XP 합계, 앞뒤 순위와의 차이 */
    private static void side(Graphics2D g, List<Entry> entries, int index, float cardTop, int cardHeight) {
        Entry entry = entries.get(index);
        float right = WIDTH - PADDING - 28;

        String gap;
        if (index == 0) {
            gap = entries.size() > 1 ? "2위와 +" + CardData.number(entry.totalXp() - entries.get(1).totalXp()) : "";
        } else {
            gap = index + "위까지 " + CardData.number(entries.get(index - 1).totalXp() - entry.totalXp());
        }

        float totalHeight = 30 * 1.1f;
        float gapHeight = CardText.lineHeightPx(g, SIDE_GAP, CardText.NORMAL);
        float blockHeight = 48 + 6 + totalHeight + (gap.isEmpty() ? 0 : 6 + gapHeight);
        float y = cardTop + (cardHeight - blockHeight) / 2f;

        CardText.drawRight(g, entry.card().rankText(), right, y, 1f, SIDE_RANK, MEDALS[index]);
        y += 48 + 6;

        // 숫자와 "XP"의 기준선을 맞춘다.
        float baseline = CardText.baseline(g, SIDE_TOTAL, y, 1.1f);
        float unitWidth = CardText.width(g, " XP", SIDE_UNIT);
        CardText.drawBaseline(g, " XP", right - unitWidth, baseline, SIDE_UNIT, MUTED);
        String total = CardData.number(entry.totalXp());
        CardText.drawBaseline(g, total, right - unitWidth - CardText.width(g, total, SIDE_TOTAL), baseline, SIDE_TOTAL, TEXT);
        y += totalHeight + 6;

        if (!gap.isEmpty()) {
            CardText.drawRight(g, gap, right, y, CardText.NORMAL, SIDE_GAP, MUTED);
        }
    }

    /** 4위부터의 한 줄 */
    private static void row(Graphics2D g, Entry entry, float top) {
        CardData data = entry.card();
        float left = PADDING;
        float right = WIDTH - PADDING;
        CardDraw.fillRound(g, left, top, right - left, ROW_HEIGHT, 14, ROW);

        float x = left + 28;
        centerLine(g, data.rankText(), x, top, ROW_RANK, MUTED);
        // 순위 칸은 52px이지만 "#10"처럼 길어지면 그만큼 넓힌다.
        x += Math.max(52, CardText.width(g, data.rankText(), ROW_RANK) + 8) + 20;

        CardDraw.avatar(g, data, x, top + (ROW_HEIGHT - 38) / 2.0, 38, 19, ROW_AVATAR, TEXT, ROW_INITIAL);
        x += 38 + 20;

        // 오른쪽부터: XP 합계(150px 칸), 레벨
        float end = right - 28;
        float baseline = CardText.baseline(g, ROW_TOTAL, top + (ROW_HEIGHT - CardText.lineHeightPx(g, ROW_TOTAL, CardText.NORMAL)) / 2f, CardText.NORMAL);
        float unitWidth = CardText.width(g, " XP", ROW_UNIT);
        CardText.drawBaseline(g, " XP", end - unitWidth, baseline, ROW_UNIT, MUTED);
        String total = CardData.number(entry.totalXp());
        float totalWidth = CardText.width(g, total, ROW_TOTAL);
        CardText.drawBaseline(g, total, end - unitWidth - totalWidth, baseline, ROW_TOTAL, TEXT);
        end -= Math.max(150, unitWidth + totalWidth) + 20;

        String level = "LV " + data.level();
        float levelWidth = CardText.width(g, level, ROW_LEVEL);
        centerLine(g, level, end - levelWidth, top, ROW_LEVEL, MUTED);
        end -= levelWidth + 20;

        centerLine(g, CardText.ellipsize(g, data.displayName(), ROW_NAME, end - x), x, top, ROW_NAME, TEXT);
    }

    /** 줄({@link #ROW_HEIGHT}) 세로 가운데에 왼쪽 정렬로 그립니다. */
    private static void centerLine(Graphics2D g, String text, float x, float rowTop, Style style, Color color) {
        float lineHeight = CardText.lineHeightPx(g, style, CardText.NORMAL);
        CardText.draw(g, text, x, rowTop + (ROW_HEIGHT - lineHeight) / 2f, CardText.NORMAL, style, color);
    }
}
