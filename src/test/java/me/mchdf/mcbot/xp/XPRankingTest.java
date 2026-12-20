package me.mchdf.mcbot.xp;

import me.mchdf.mcbot.xp.XPRanking.Period;
import me.mchdf.mcbot.xp.XPRanking.Player;
import me.mchdf.mcbot.xp.XPRanking.Ranked;
import me.mchdf.mcbot.xp.card.CardTheme;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class XPRankingTest {

    private static Player player(String id, int level, int xp) {
        return new Player(id, id, level, xp, CardTheme.DEFAULT, 0, true);
    }

    private static List<Ranked> many(int count) {
        List<Player> players = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            players.add(player(String.format("u%03d", i), 100 - i, 0));
        }
        return XPRanking.rank(players, null);
    }

    @Test
    void allTimeRanksByLevelThenXpAndSharesRankOnTies() {
        List<Ranked> ranked = XPRanking.rank(List.of(
                player("c", 3, 50), player("a", 5, 10), player("d", 3, 50), player("b", 5, 200), player("e", 1, 0)), null);

        assertEquals(List.of("b", "a", "c", "d", "e"), ranked.stream().map(r -> r.player().userId()).toList());
        assertEquals(List.of(1, 2, 3, 3, 5), ranked.stream().map(Ranked::rank).toList());
        // 5레벨 200 XP = 300 × (1 + 2 + 3 + 4) + 200
        assertEquals(3200, ranked.get(0).score());
    }

    @Test
    void periodRanksByXpGainedAndLeavesOutPlayersWithoutAny() {
        List<Ranked> ranked = XPRanking.rank(
                List.of(player("a", 30, 0), player("b", 2, 0), player("c", 9, 0), player("d", 1, 0)),
                Map.of("b", 500L, "c", 500L, "d", 20L, "gone", 900L));

        assertEquals(List.of("b", "c", "d"), ranked.stream().map(r -> r.player().userId()).toList());
        assertEquals(List.of(1, 1, 3), ranked.stream().map(Ranked::rank).toList());
        assertEquals(20, ranked.get(2).score());
    }

    @Test
    void firstPageHoldsEightAndLaterPagesTen() {
        assertEquals(1, XPRanking.pageCount(0));
        assertEquals(1, XPRanking.pageCount(8));
        assertEquals(2, XPRanking.pageCount(9));
        assertEquals(2, XPRanking.pageCount(18));
        assertEquals(3, XPRanking.pageCount(19));

        List<Ranked> ranked = many(19);
        assertEquals(8, XPRanking.page(ranked, 0).size());
        assertEquals(10, XPRanking.page(ranked, 1).size());
        assertEquals(9, XPRanking.page(ranked, 1).get(0).rank());
        assertEquals(1, XPRanking.page(ranked, 2).size());
        assertEquals(19, XPRanking.page(ranked, 2).get(0).rank());
        assertTrue(XPRanking.page(ranked, 3).isEmpty());
        assertTrue(XPRanking.page(ranked, -1).isEmpty());
        assertTrue(XPRanking.page(List.of(), 0).isEmpty());
    }

    @Test
    void ownLineShowsGapToTheRankAbove() {
        List<Ranked> ranked = XPRanking.rank(List.of(
                player("a", 3, 100), player("b", 2, 250), player("c", 2, 250), player("d", 1, 40)), null);

        // a: 900 + 100, b · c: 300 + 250, d: 40
        assertEquals("내 순위 #1 · 2위와 +450 XP", XPRanking.ownLine(ranked, "a", false));
        assertEquals("내 순위 #2 · 1위까지 450 XP", XPRanking.ownLine(ranked, "b", false));
        assertEquals("내 순위 #2 · 1위까지 450 XP", XPRanking.ownLine(ranked, "c", false));
        assertEquals("내 순위 #4 · 2위까지 510 XP", XPRanking.ownLine(ranked, "d", false));
    }

    @Test
    void aheadSkipsTiedPlayers() {
        List<Ranked> ranked = XPRanking.rank(List.of(
                player("a", 3, 100), player("b", 2, 250), player("c", 2, 250), player("d", 1, 40)), null);

        assertNull(XPRanking.ahead(ranked, 0));
        assertEquals("a", XPRanking.ahead(ranked, 1).player().userId());
        assertEquals("a", XPRanking.ahead(ranked, 2).player().userId());
        assertEquals(2, XPRanking.ahead(ranked, 3).rank());
    }

    @Test
    void ownLineWithoutAnyoneToCompareOrWithoutRank() {
        List<Ranked> alone = XPRanking.rank(List.of(player("a", 1, 0)), null);
        assertEquals("내 순위 #1", XPRanking.ownLine(alone, "a", false));
        assertEquals("내 순위 없음", XPRanking.ownLine(alone, "x", false));
        assertEquals("내 순위 없음 · 이 기간에 얻은 XP가 아직 없어요", XPRanking.ownLine(List.of(), "a", true));
    }

    @Test
    void periodStartsOnTheFirstOfTheMonthAndOnMonday() {
        LocalDate saturday = LocalDate.of(2026, 12, 19);
        assertNull(Period.ALL.start(saturday));
        assertEquals(LocalDate.of(2026, 12, 1), Period.MONTH.start(saturday));
        assertEquals(LocalDate.of(2026, 12, 14), Period.WEEK.start(saturday));
        assertEquals(LocalDate.of(2026, 12, 14), Period.WEEK.start(LocalDate.of(2026, 12, 14)));
        assertEquals(Period.ALL, Period.fromKey("nope"));
        assertEquals(Period.WEEK, Period.fromKey("week"));
    }
}
