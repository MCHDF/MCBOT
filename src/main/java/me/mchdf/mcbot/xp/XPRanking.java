package me.mchdf.mcbot.xp;

import me.mchdf.mcbot.xp.card.CardData;
import me.mchdf.mcbot.xp.card.CardTheme;
import org.jetbrains.annotations.Nullable;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 리더보드의 순위 계산과 페이지 나누기. 유저 데이터나 Discord에 닿지 않는 계산만 모았습니다.
 * <p>
 * 첫 페이지는 {@link #FIRST_PAGE_SIZE}명(그중 {@link #CARDS}명은 카드 이미지, 다음 {@link #PROFILES}명은 프로필 사진이 붙은 줄),
 * 다음 페이지부터는 {@link #PAGE_SIZE}명씩입니다.
 */
public final class XPRanking {

    /** 첫 페이지에서 카드 이미지로 보여 주는 인원 */
    public static final int CARDS = 1;
    /** 첫 페이지에서 카드 다음에 프로필 사진과 함께 보여 주는 인원 */
    public static final int PROFILES = 2;
    public static final int FIRST_PAGE_SIZE = 8;
    public static final int PAGE_SIZE = 10;

    /**
     * 순위를 매기는 기간. {@link #key}는 버튼 ID에 들어가므로 바꾸면 안 됩니다.
     */
    public enum Period {
        /** 지금까지 모은 XP 전체 (레벨 → XP 순서) */
        ALL("all", "전체"),
        /** 이번 달 1일부터 얻은 XP */
        MONTH("month", "이번 달"),
        /** 이번 주 월요일부터 얻은 XP */
        WEEK("week", "이번 주");

        public final String key;
        public final String label;

        Period(String key, String label) {
            this.key = key;
            this.label = label;
        }

        /** 모르는 값이면 {@link #ALL} */
        public static Period fromKey(@Nullable String key) {
            for (Period period : values()) {
                if (period.key.equals(key)) {
                    return period;
                }
            }
            return ALL;
        }

        /** 기간의 첫날. {@link #ALL}이면 null */
        public @Nullable LocalDate start(LocalDate today) {
            return switch (this) {
                case ALL -> null;
                case MONTH -> today.withDayOfMonth(1);
                case WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            };
        }
    }

    /** 순위를 매길 유저 한 명. 이벤트 스레드에서 유저 데이터를 읽어 복사한 값입니다. */
    public record Player(String userId, String name, int level, int xp, CardTheme theme, int accent, boolean banner) {
    }

    /**
     * @param rank  순위 (1부터). 점수가 같으면 같은 순위
     * @param score 전체 기간이면 지금까지 모은 XP 합계, 아니면 그 기간에 얻은 XP
     */
    public record Ranked(Player player, int rank, long score) {
    }

    private static final Comparator<Player> BY_LEVEL = Comparator
            .comparingInt(Player::level).reversed()
            .thenComparing(Comparator.comparingInt(Player::xp).reversed())
            .thenComparing(Player::userId);

    private XPRanking() {
    }

    /**
     * 순위를 매깁니다 (1위부터).
     *
     * @param periodXp 기간 동안 얻은 XP (유저 ID → XP). null이면 전체 기간으로, 레벨 → XP 순서로 매깁니다.
     *                 기간이 있으면 그 기간에 XP를 얻은 유저만 나옵니다.
     */
    public static List<Ranked> rank(Collection<Player> players, @Nullable Map<String, Long> periodXp) {
        List<Ranked> ranked = new ArrayList<>();
        if (periodXp == null) {
            // XP 카드의 순위(XPManager.rankOf)와 같은 기준: 레벨과 XP가 같으면 같은 순위
            List<Player> sorted = players.stream().sorted(BY_LEVEL).toList();
            for (int i = 0; i < sorted.size(); i++) {
                Player player = sorted.get(i);
                boolean tied = i > 0 && sorted.get(i - 1).level() == player.level() && sorted.get(i - 1).xp() == player.xp();
                ranked.add(new Ranked(player, tied ? ranked.get(i - 1).rank() : i + 1,
                        XPManager.totalXP(player.level(), player.xp())));
            }
            return ranked;
        }

        record Scored(Player player, long score) {
        }
        List<Scored> sorted = players.stream()
                .map(player -> new Scored(player, periodXp.getOrDefault(player.userId(), 0L)))
                .filter(scored -> scored.score() > 0)
                .sorted(Comparator.comparingLong(Scored::score).reversed()
                        .thenComparing(scored -> scored.player().userId()))
                .toList();
        for (int i = 0; i < sorted.size(); i++) {
            Scored scored = sorted.get(i);
            boolean tied = i > 0 && sorted.get(i - 1).score() == scored.score();
            ranked.add(new Ranked(scored.player(), tied ? ranked.get(i - 1).rank() : i + 1, scored.score()));
        }
        return ranked;
    }

    /** 페이지 수 (한 명도 없어도 1) */
    public static int pageCount(int size) {
        if (size <= FIRST_PAGE_SIZE) {
            return 1;
        }
        return 1 + (size - FIRST_PAGE_SIZE + PAGE_SIZE - 1) / PAGE_SIZE;
    }

    /** {@code page}(0부터)의 첫 번째 사람이 전체에서 몇 번째인지 (0부터) */
    public static int pageOffset(int page) {
        return page <= 0 ? 0 : FIRST_PAGE_SIZE + (page - 1) * PAGE_SIZE;
    }

    /** {@code page}(0부터)에 나오는 사람들. 범위를 벗어나면 빈 목록 */
    public static List<Ranked> page(List<Ranked> ranked, int page) {
        int from = pageOffset(page);
        if (page < 0 || from >= ranked.size()) {
            return List.of();
        }
        int to = Math.min(ranked.size(), from + (page == 0 ? FIRST_PAGE_SIZE : PAGE_SIZE));
        return ranked.subList(from, to);
    }

    /** {@code index}번째 사람의 바로 위 순위 (동점인 사람은 건너뜀). 위에 아무도 없으면 null */
    public static @Nullable Ranked ahead(List<Ranked> ranked, int index) {
        int rank = ranked.get(index).rank();
        for (int i = index - 1; i >= 0; i--) {
            if (ranked.get(i).rank() < rank) {
                return ranked.get(i);
            }
        }
        return null;
    }

    /**
     * 리더보드를 연 사람의 순위 한 줄. 예: {@code 내 순위 #3 · 2위까지 7,510 XP}
     *
     * @param period 기간을 정해 매긴 순위인지 (순위에 없을 때의 안내가 달라집니다)
     */
    public static String ownLine(List<Ranked> ranked, String userId, boolean period) {
        int index = -1;
        for (int i = 0; i < ranked.size(); i++) {
            if (ranked.get(i).player().userId().equals(userId)) {
                index = i;
                break;
            }
        }
        if (index < 0) {
            return period ? "내 순위 없음 · 이 기간에 얻은 XP가 아직 없어요" : "내 순위 없음";
        }
        Ranked own = ranked.get(index);
        String line = "내 순위 #" + own.rank();

        // 바로 위 순위(동점인 사람은 건너뜀)와의 차이. 1위면 바로 아래 순위와의 차이
        Ranked ahead = ahead(ranked, index);
        if (ahead != null) {
            return line + " · " + ahead.rank() + "위까지 " + CardData.number(ahead.score() - own.score()) + " XP";
        }
        for (int i = index + 1; i < ranked.size(); i++) {
            Ranked behind = ranked.get(i);
            if (behind.rank() > own.rank()) {
                return line + " · " + behind.rank() + "위와 +" + CardData.number(own.score() - behind.score()) + " XP";
            }
        }
        return line;
    }
}
