package me.mchdf.mcbot.xp.card.theme;

import me.mchdf.mcbot.xp.card.CardData;
import me.mchdf.mcbot.xp.card.CardDraw;
import me.mchdf.mcbot.xp.card.CardFonts.Family;
import me.mchdf.mcbot.xp.card.CardPainter;
import me.mchdf.mcbot.xp.card.CardText;
import me.mchdf.mcbot.xp.card.CardText.Style;

import java.awt.Color;
import java.awt.Graphics2D;

/** 8 · 주간 활동: 오른쪽에 최근 7일 동안 날마다 얻은 XP를 막대로 보여 줍니다. */
public final class WeeklyCard implements CardPainter {

    private static final Color BACKGROUND = CardDraw.hex("#0F241D");
    private static final Color TEXT = CardDraw.hex("#EDF5F0");
    private static final Color MUTED = CardDraw.hex("#A9C2B6");
    private static final Color TRACK = CardDraw.hex("#1D3B30");
    private static final Color PANEL = CardDraw.hex("#16302A");
    private static final Color BAR = CardDraw.hex("#2C5245");

    private static final Style NAME = new Style(Family.INTER, 700, 30);
    private static final Style HANDLE = new Style(Family.INTER, 400, 16);
    private static final Style LABEL = new Style(Family.INTER, 600, 14, 0.08f);
    private static final Style VALUE = new Style(Family.INTER, 800, 32);
    private static final Style CAPTION = new Style(Family.INTER, 400, 15);
    private static final Style CAPTION_STRONG = new Style(Family.INTER, 600, 15);
    private static final Style INITIAL = new Style(Family.INTER, 800, 28);
    private static final Style PANEL_LABEL = new Style(Family.INTER, 600, 14);
    private static final Style PANEL_VALUE = new Style(Family.INTER, 800, 24);
    private static final Style PANEL_EMPTY = new Style(Family.INTER, 700, 18);
    private static final Style DAY = new Style(Family.INTER, 400, 13);
    private static final Style DAY_TODAY = new Style(Family.INTER, 700, 13);

    private static final String[] DAYS = {"월", "화", "수", "목", "금", "토", "일"};

    private static final float PANEL_WIDTH = 300;
    private static final float PANEL_LEFT = CardDraw.WIDTH - 44 - PANEL_WIDTH;
    private static final float BAR_AREA = 96;

    @Override
    public void paint(Graphics2D g, CardData data) {
        Color accent = data.accent();
        CardDraw.fillRect(g, 0, 0, CardDraw.WIDTH, CardDraw.HEIGHT, BACKGROUND);
        paintProfile(g, data, accent);
        paintWeek(g, data, accent);
    }

    /** 왼쪽 단: 프로필 · 레벨/순위 · 진행 막대 */
    private static void paintProfile(Graphics2D g, CardData data, Color accent) {
        float left = 44;
        float right = PANEL_LEFT - 40;
        float captionHeight = CardText.lineHeightPx(g, CAPTION, CardText.NORMAL);
        float total = 64 + 18 + 32 + 18 + 14 + 10 + captionHeight;
        float top = (CardDraw.HEIGHT - total) / 2f;

        // 아바타 · 이름
        CardDraw.avatar(g, data, left, top, 64, 32, accent, BACKGROUND, INITIAL);
        float nameLeft = left + 64 + 16;
        float nameWidth = right - nameLeft;
        float nameHeight = 30 * 1.15f;
        String handle = data.handle();
        float blockHeight = handle.isEmpty() ? nameHeight : nameHeight + 2 + CardText.lineHeightPx(g, HANDLE, CardText.NORMAL);
        float blockTop = top + 32 - blockHeight / 2f;
        CardText.draw(g, CardText.ellipsize(g, data.displayName(), NAME, nameWidth), nameLeft, blockTop, 1.15f, NAME, TEXT);
        if (!handle.isEmpty()) {
            CardText.draw(g, CardText.ellipsize(g, handle, HANDLE, nameWidth), nameLeft, blockTop + nameHeight + 2, CardText.NORMAL, HANDLE, MUTED);
        }

        // LEVEL · RANK (기준선 맞춤)
        float statTop = top + 64 + 18;
        float baseline = CardText.baseline(g, VALUE, statTop, 1f);
        float x = left;
        x += CardText.drawBaseline(g, "LEVEL", x, baseline, LABEL, MUTED) + 8;
        x += CardText.drawBaseline(g, String.valueOf(data.level()), x, baseline, VALUE, accent) + 20;
        x += CardText.drawBaseline(g, "RANK", x, baseline, LABEL, MUTED) + 8;
        CardText.drawBaseline(g, data.rankText(), x, baseline, VALUE, TEXT);

        // 진행 막대
        float barTop = statTop + 32 + 18;
        CardDraw.bar(g, left, barTop, right - left, 14, 7, data.progress(), TRACK, accent);

        // 막대 아래 설명
        float captionTop = barTop + 14 + 10;
        float width = CardText.draw(g, CardData.number(data.xp()), left, captionTop, CardText.NORMAL, CAPTION_STRONG, TEXT);
        CardText.draw(g, " / " + CardData.number(data.required()) + " XP", left + width, captionTop, CardText.NORMAL, CAPTION, MUTED);
        CardText.drawRight(g, "다음 레벨까지 " + CardData.number(data.remaining()) + " XP", right, captionTop, CardText.NORMAL, CAPTION, MUTED);
    }

    /** 오른쪽 상자: 최근 7일 막대 그래프 */
    private static void paintWeek(Graphics2D g, CardData data, Color accent) {
        int[] recent = data.recentXp();
        boolean recorded = recent != null && recent.length == 7;
        long sum = 0;
        int max = 0;
        if (recorded) {
            for (int value : recent) {
                sum += Math.max(0, value);
                max = Math.max(max, value);
            }
        }

        float headHeight = CardText.lineHeightPx(g, PANEL_VALUE, CardText.NORMAL);
        float dayHeight = CardText.lineHeightPx(g, DAY, CardText.NORMAL);
        float height = 18 + headHeight + 12 + BAR_AREA + 12 + dayHeight + 18;
        float top = (CardDraw.HEIGHT - height) / 2f;
        CardDraw.fillRound(g, PANEL_LEFT, top, PANEL_WIDTH, height, 18, PANEL);

        float left = PANEL_LEFT + 22;
        float right = PANEL_LEFT + PANEL_WIDTH - 22;

        // 머리줄 (기준선 맞춤)
        float baseline = CardText.baseline(g, PANEL_VALUE, top + 18, CardText.NORMAL);
        CardText.drawBaseline(g, "최근 7일", left, baseline, PANEL_LABEL, MUTED);
        String value = recorded ? "+" + CardData.number(sum) + " XP" : "기록 없음";
        Style valueStyle = recorded ? PANEL_VALUE : PANEL_EMPTY;
        CardText.drawBaseline(g, value, right - CardText.width(g, value, valueStyle), baseline, valueStyle, recorded ? accent : MUTED);

        // 막대 7개 (가장 오래된 날 → 오늘)
        float gap = 10;
        float barWidth = (right - left - gap * 6) / 7f;
        float barBottom = top + 18 + headHeight + 12 + BAR_AREA;
        float dayTop = barBottom + 12;
        int today = Math.floorMod(data.todayIndex(), 7);
        for (int i = 0; i < 7; i++) {
            float x = left + i * (barWidth + gap);
            float barHeight = 4;
            if (recorded && max > 0) {
                barHeight = Math.max(4, BAR_AREA * Math.max(0, recent[i]) / max);
            }
            boolean isToday = i == 6;
            CardDraw.fillRound(g, x, barBottom - barHeight, barWidth, barHeight, 6, isToday ? accent : BAR);

            String day = DAYS[Math.floorMod(today - (6 - i), 7)];
            CardText.drawCenter(g, day, x + barWidth / 2f, dayTop, CardText.NORMAL,
                    isToday ? DAY_TODAY : DAY, isToday ? TEXT : MUTED);
        }
    }
}
