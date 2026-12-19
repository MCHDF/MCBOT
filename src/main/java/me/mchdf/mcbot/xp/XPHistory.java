package me.mchdf.mcbot.xp;

import me.mchdf.mcbot.database.SQLDataSource;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;

/**
 * 날짜별로 얻은 XP 기록 ({@code xp_daily}). "주간 활동" 카드 테마의 최근 7일 그래프와 리더보드의 기간별 순위에 씁니다.
 * <p>
 * 메시지마다 DB에 쓰지 않도록 메모리에 모아 두었다가 유저 데이터를 저장할 때({@link #flush}) 함께 더합니다.
 * 이벤트 스레드(기록)와 저장 타이머 · 카드 스레드(조회)가 같이 쓰므로 모든 접근을 동기화합니다.
 */
public final class XPHistory {

    private static final Logger LOGGER = LoggerFactory.getLogger(XPHistory.class);

    /** 하루의 경계를 정하는 시간대 */
    public static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    public static final int DAYS = 7;

    /** 아직 DB에 더하지 않은 XP: 유저 ID → 날짜 → XP */
    private static final Map<String, Map<LocalDate, Integer>> PENDING = new HashMap<>();

    /**
     * 저장({@link #flush})을 한 번에 하나만 돌리고, 저장 중에는 조회({@link #recent})를 기다리게 한다.
     * 종료 훅의 저장이 타이머의 저장과 겹치면, 타이머가 꺼내 간 기록이 커밋되기 전에 프로세스가 끝나 사라질 수 있다.
     */
    private static final Object FLUSH_LOCK = new Object();

    private XPHistory() {
    }

    public static LocalDate today() {
        return LocalDate.now(ZONE);
    }

    /** 얻은 XP를 오늘 날짜로 기록합니다. 0 이하는 무시합니다. */
    public static void record(String userId, int amount) {
        record(userId, today(), amount);
    }

    static synchronized void record(String userId, LocalDate day, int amount) {
        if (userId == null || amount <= 0) {
            return;
        }
        PENDING.computeIfAbsent(userId, id -> new HashMap<>()).merge(day, amount, Integer::sum);
    }

    /** 모아 둔 기록을 꺼내고 비웁니다. */
    static synchronized Map<String, Map<LocalDate, Integer>> drain() {
        Map<String, Map<LocalDate, Integer>> drained = new HashMap<>(PENDING);
        PENDING.clear();
        return drained;
    }

    /**
     * 저장에 실패한 기록을 다시 넣습니다.
     * DB가 계속 실패해도 메모리가 끝없이 늘지 않도록, 그래프에 더는 나오지 않는 오래된 날짜는 버립니다.
     */
    static synchronized void restore(Map<String, Map<LocalDate, Integer>> drained, LocalDate today) {
        LocalDate oldest = today.minusDays(DAYS - 1);
        drained.forEach((userId, days) -> days.forEach((day, amount) -> {
            if (!day.isBefore(oldest)) {
                record(userId, day, amount);
            }
        }));
    }

    static synchronized int pending(String userId, LocalDate day) {
        Map<LocalDate, Integer> days = PENDING.get(userId);
        return days == null ? 0 : days.getOrDefault(day, 0);
    }

    /**
     * 모아 둔 기록을 DB에 더합니다. 실패하면 다음 저장 때 다시 시도합니다.
     *
     * @return 저장에 성공했거나 저장할 것이 없으면 true
     */
    public static boolean flush() {
        synchronized (FLUSH_LOCK) {
            return flushLocked();
        }
    }

    private static boolean flushLocked() {
        Map<String, Map<LocalDate, Integer>> drained = drain();
        if (drained.isEmpty()) {
            return true;
        }
        try (
                Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO xp_daily (user_id, day, xp) VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE xp = xp + VALUES(xp)")
        ) {
            // 일부만 들어간 뒤 실패하면 다시 넣을 때 두 번 더해지므로 한 트랜잭션으로 묶는다.
            connection.setAutoCommit(false);
            boolean committed = false;
            try {
                for (Map.Entry<String, Map<LocalDate, Integer>> user : drained.entrySet()) {
                    for (Map.Entry<LocalDate, Integer> day : user.getValue().entrySet()) {
                        statement.setString(1, user.getKey());
                        statement.setDate(2, Date.valueOf(day.getKey()));
                        statement.setInt(3, day.getValue());
                        statement.addBatch();
                    }
                }
                statement.executeBatch();
                connection.commit();
                committed = true;
            } catch (Exception e) {
                connection.rollback();
                throw e;
            } finally {
                try {
                    connection.setAutoCommit(true);
                } catch (Exception e) {
                    // 커밋은 이미 끝났다. 여기서 실패했다고 기록을 다시 넣으면 두 번 더해지므로 넘어간다.
                    if (!committed) {
                        LOGGER.warn("일별 XP 기록 저장 후 연결 정리 실패: {}", e.toString());
                    }
                }
            }
            return true;
        } catch (Exception e) {
            LOGGER.warn("일별 XP 기록 저장 실패 (다음 저장 때 다시 시도): {}", e.toString());
            restore(drained, today());
            return false;
        }
    }

    /**
     * {@code from}부터 오늘까지 유저마다 얻은 XP 합계 (유저 ID → XP). DB 조회가 필요하므로 이벤트 스레드 밖에서 부릅니다.
     * 그 기간에 XP를 얻지 않은 유저는 들어 있지 않습니다.
     *
     * @return 기록을 읽지 못하면 null
     */
    public static @Nullable Map<String, Long> totalsSince(LocalDate from) {
        // recent와 같은 이유로 저장이 끝난 뒤에 읽는다.
        synchronized (FLUSH_LOCK) {
            Map<String, Long> totals = new HashMap<>();
            try (
                    Connection connection = SQLDataSource.getConnection();
                    PreparedStatement statement = connection.prepareStatement(
                            "SELECT user_id, SUM(xp) AS total FROM xp_daily WHERE day >= ? GROUP BY user_id")
            ) {
                statement.setDate(1, Date.valueOf(from));
                try (ResultSet rs = statement.executeQuery()) {
                    while (rs.next()) {
                        totals.put(rs.getString("user_id"), rs.getLong("total"));
                    }
                }
            } catch (Exception e) {
                LOGGER.warn("기간별 XP 합계 조회 실패: from={} {}", from, e.toString());
                return null;
            }
            addPending(totals, from);
            return totals;
        }
    }

    /** 아직 DB에 더하지 않은 XP 중 {@code from} 이후의 것을 합계에 더합니다. */
    static synchronized void addPending(Map<String, Long> totals, LocalDate from) {
        PENDING.forEach((userId, days) -> days.forEach((day, amount) -> {
            if (!day.isBefore(from)) {
                totals.merge(userId, (long) amount, Long::sum);
            }
        }));
    }

    /**
     * 최근 7일 동안 날마다 얻은 XP (가장 오래된 날 → 오늘). DB 조회가 필요하므로 이벤트 스레드 밖에서 부릅니다.
     *
     * @return 길이 7의 배열. 기록을 읽지 못하면 null
     */
    public static @Nullable int[] recent(String userId) {
        // 저장이 기록을 꺼낸 뒤 커밋하기 전에는 그 XP가 DB에도 메모리에도 없으므로, 저장이 끝난 뒤에 읽는다.
        synchronized (FLUSH_LOCK) {
            return recentLocked(userId);
        }
    }

    private static @Nullable int[] recentLocked(String userId) {
        LocalDate today = today();
        LocalDate oldest = today.minusDays(DAYS - 1);
        int[] result = new int[DAYS];
        try (
                Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT day, xp FROM xp_daily WHERE user_id = ? AND day >= ?")
        ) {
            statement.setString(1, userId);
            statement.setDate(2, Date.valueOf(oldest));
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    int index = (int) ChronoUnit.DAYS.between(oldest, rs.getDate("day").toLocalDate());
                    if (index >= 0 && index < DAYS) {
                        result[index] += rs.getInt("xp");
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.warn("일별 XP 기록 조회 실패: user={} {}", userId, e.toString());
            return null;
        }
        for (int i = 0; i < DAYS; i++) {
            result[i] += pending(userId, oldest.plusDays(i));
        }
        return result;
    }
}
