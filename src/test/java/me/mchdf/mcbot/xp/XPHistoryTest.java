package me.mchdf.mcbot.xp;

import me.mchdf.mcbot.users.UserData;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class XPHistoryTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 19);

    @Test
    void recordAddsUpPerUserAndDayAndIgnoresNonPositiveAmounts() {
        String user = UUID.randomUUID().toString();
        XPHistory.record(user, TODAY, 3);
        XPHistory.record(user, TODAY, 4);
        XPHistory.record(user, TODAY, 0);
        XPHistory.record(user, TODAY, -10);
        XPHistory.record(user, TODAY.minusDays(1), 5);

        assertEquals(7, XPHistory.pending(user, TODAY));
        assertEquals(5, XPHistory.pending(user, TODAY.minusDays(1)));
        assertEquals(0, XPHistory.pending(user, TODAY.minusDays(2)));
    }

    @Test
    void gainedXpIsRecordedForToday() {
        UserData data = new UserData(UUID.randomUUID().toString());
        data.addXP(12);
        data.addXP(-5);

        assertEquals(12, XPHistory.pending(data.getId(), XPHistory.today()));
    }

    @Test
    void restoreAfterFailedSaveKeepsRecentDaysAndDropsOldOnes() {
        String user = UUID.randomUUID().toString();
        XPHistory.record(user, TODAY, 9);
        XPHistory.record(user, TODAY.minusDays(6), 2);
        XPHistory.record(user, TODAY.minusDays(7), 100);

        Map<String, Map<LocalDate, Integer>> drained = XPHistory.drain();
        assertEquals(0, XPHistory.pending(user, TODAY));

        // 저장을 기다리는 동안 새로 얻은 XP와 합쳐져야 한다.
        XPHistory.record(user, TODAY, 1);
        XPHistory.restore(drained, TODAY);

        assertEquals(10, XPHistory.pending(user, TODAY));
        assertEquals(2, XPHistory.pending(user, TODAY.minusDays(6)));
        assertEquals(0, XPHistory.pending(user, TODAY.minusDays(7)));
    }
}
