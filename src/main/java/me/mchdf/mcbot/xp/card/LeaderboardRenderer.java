package me.mchdf.mcbot.xp.card;

import me.mchdf.mcbot.xp.card.CardFonts.Family;
import me.mchdf.mcbot.xp.card.CardText.Style;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * 리더보드 이미지.
 * <p>
 * 1 · 2 · 3위는 각자 고른 테마의 XP 카드를 점점 작게(역계단) 그리고 오른쪽에 순위 칸을 둡니다.
 * 4위부터는 한 줄짜리 목록으로 그립니다.
 * Discord에서 메시지 폭에 꽉 차게 보이도록 가로로 넓은 패널 여러 장으로 나눠 그립니다.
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
    /** 패널의 가로세로 비율 하한. Discord는 이미지 높이를 약 350px로 제한해, 이보다 세로로 길면 폭이 줄어든다. */
    private static final double MIN_ASPECT = 2.0;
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

    /** 패널에 세로로 쌓는 한 덩어리 (제목 줄, 카드 한 장, 4위부터의 목록) */
    private record Block(int height, int gapBefore, Painter painter) {
    }

    private interface Painter {
        void paint(Graphics2D g, float top);
    }

    /**
     * 리더보드를 위에서 아래로 이어 붙일 패널 여러 장으로 그립니다.
     * <p>
     * Discord는 세로로 긴 이미지를 높이에 맞춰 줄여서 보여 주므로, 한 장으로 그리면 메시지 폭을 다 쓰지 못합니다.
     * 패널마다 가로세로 비율을 {@link #MIN_ASPECT} 이상으로 지켜 모두 메시지 폭에 꽉 차게 합니다.
     *
     * @param title   왼쪽 위 제목
     * @param entries 순위 순서대로 (1위부터)
     * @return 패널들 (모두 폭 {@link #WIDTH}, 한 장 이상)
     */
    public static List<BufferedImage> panels(String title, List<Entry> entries) {
        int cards = Math.min(CARD_SCALES.length, entries.size());

        List<Block> blocks = new ArrayList<>();
        blocks.add(new Block(HEADER_HEIGHT, 0, (g, top) -> header(g, title, entries.size(), top)));
        if (entries.isEmpty()) {
            blocks.add(new Block(ROW_HEIGHT, SECTION_GAP, (g, top) -> CardText.drawCentered(g, "아직 순위에 오른 유저가 없어요",
                    PADDING, top, WIDTH - PADDING * 2, ROW_HEIGHT, EMPTY, MUTED)));
        }
        for (int i = 0; i < cards; i++) {
            int index = i;
            int cardHeight = (int) Math.round(CardDraw.HEIGHT * CARD_SCALES[i]);
            blocks.add(new Block(cardHeight, i == 0 ? SECTION_GAP : CARD_GAP, (g, top) -> {
                Entry entry = entries.get(index);
                BufferedImage card = XPCardRenderer.card(entry.theme(), entry.card(), CARD_SCALES[index]);
                g.drawImage(card, PADDING, Math.round(top), null);
                side(g, entries, index, top, card.getHeight());
            }));
        }
        int rows = entries.size() - cards;
        if (rows > 0) {
            blocks.add(new Block(rows * ROW_HEIGHT + (rows - 1) * ROW_GAP, SECTION_GAP, (g, top) -> {
                float y = top;
                for (int i = cards; i < entries.size(); i++) {
                    row(g, entries.get(i), y);
                    y += ROW_HEIGHT + ROW_GAP;
                }
            }));
        }

        // 위에서부터 패널에 채우고, 비율을 못 지키게 되면 다음 패널로 넘긴다. 제목 줄은 항상 다음 덩어리와 같은 패널에 둔다.
        int maxHeight = (int) (WIDTH / MIN_ASPECT);
        List<BufferedImage> panels = new ArrayList<>();
        List<Block> current = new ArrayList<>();
        int height = PADDING * 2;
        for (int i = 0; i < blocks.size(); i++) {
            Block block = blocks.get(i);
            boolean keepWithHeader = i == 1;
            int added = block.height() + (current.isEmpty() ? 0 : block.gapBefore());
            if (!current.isEmpty() && !keepWithHeader && height + added > maxHeight) {
                panels.add(panel(current, height));
                current = new ArrayList<>();
                height = PADDING * 2;
                added = block.height();
            }
            current.add(block);
            height += added;
        }
        panels.add(panel(current, height));
        return panels;
    }

    private static BufferedImage panel(List<Block> blocks, int height) {
        BufferedImage image = new BufferedImage(WIDTH, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            CardDraw.quality(g);
            // 모서리를 매끄럽게: 둥근 바탕을 먼저 그리고 나머지는 그 안쪽에만 그린다.
            CardDraw.fillRound(g, 0, 0, WIDTH, height, RADIUS, BACKGROUND);
            float y = PADDING;
            for (int i = 0; i < blocks.size(); i++) {
                Block block = blocks.get(i);
                if (i > 0) {
                    y += block.gapBefore();
                }
                block.painter().paint(g, y);
                y += block.height();
            }
        } finally {
            g.dispose();
        }
        return image;
    }

    /** 제목 줄: 왼쪽에 제목, 오른쪽에 인원 */
    private static void header(Graphics2D g, String title, int count, float y) {
        float subtitleWidth = CardText.width(g, "TOP " + count, SUBTITLE);
        float subtitleHeight = CardText.lineHeightPx(g, SUBTITLE, CardText.NORMAL);
        String shownTitle = CardText.ellipsize(g, title, TITLE, WIDTH - PADDING * 2 - subtitleWidth - 24);
        CardText.draw(g, shownTitle, PADDING, y + (HEADER_HEIGHT - 34 * 1.2f) / 2f, 1.2f, TITLE, TEXT);
        if (count > 0) {
            CardText.drawRight(g, "TOP " + count, WIDTH - PADDING, y + (HEADER_HEIGHT - subtitleHeight) / 2f,
                    CardText.NORMAL, SUBTITLE, MUTED);
        }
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
