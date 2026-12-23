package me.mchdf.mcbot.dashboard;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import me.mchdf.mcbot.log.LogCategory;
import me.mchdf.mcbot.log.LogConfig;
import net.dv8tion.jda.api.Permission;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 접속한 사용자가 볼 수 있는 채널만 보이고, 고를 수 있는지 */
class DashboardChannelsTest {

    private static final LogConfig EMPTY = LogConfig.defaults();

    private final FakeGuild fake = new FakeGuild()
            .category(100, "공개").text(101, "공개/잡담", 100)
            .category(110, "비밀").text(111, "비밀/운영", 110).text(112, "비밀/회의", 110)
            .category(120, "반쯤").text(121, "반쯤/공지", 120).text(122, "반쯤/회의", 120)
            .voice(130, "멤버 수").voice(131, "비밀 음성")
            .hide(110, 111, 112, 120, 122, 131);

    @Test
    void ownersSeeEverything() {
        assertEquals(10, DashboardService.channels(fake.owner()).size());
    }

    @Test
    void othersSeeOnlyTheirChannels() {
        // 카테고리는 안의 채널이 보이면 보이고, 연결할 수 없는 음성 채널도 볼 수 있으면 보인다.
        assertEquals(List.of("공개", "공개/잡담", "반쯤", "반쯤/공지", "멤버 수"),
                FakeGuild.names(DashboardService.channels(fake.viewer())));
    }

    @Test
    void logSettingsRejectHiddenChannelsWithoutNamingThem() {
        LogConfig hidden = log(111L, Set.of(112L));
        List<String> problems = DashboardService.validateLog(fake.viewer(), EMPTY, hidden);
        assertEquals(2, problems.size(), problems.toString());
        assertFalse(problems.toString().contains("비밀"));
        assertEquals(problems, DashboardService.validateLog(fake.viewer(), EMPTY, log(998L, Set.of(999L))));
        assertEquals(List.of(), DashboardService.validateLog(fake.owner(), EMPTY, hidden));
    }

    @Test
    void hiddenDefaultChannelDoesNotLeakThroughPermissionProblems() {
        fake.botLacks(111, Permission.MESSAGE_SEND);
        LogConfig hidden = log(111L, Set.of());
        assertEquals(1, DashboardService.validateLog(fake.viewer(), EMPTY, hidden).size());

        List<String> stored = DashboardService.validateLog(fake.viewer(), hidden, hidden);
        assertEquals(1, stored.size());
        assertTrue(stored.get(0).contains("볼 수 없는 채널의 메시지 보내기 권한이 없어요."), stored.toString());
    }

    @Test
    void storedChannelsCanBeSavedAgain() {
        LogConfig stored = log(111L, Set.of(112L));
        assertEquals(List.of(), DashboardService.validateLog(fake.viewer(), stored, stored));
    }

    @Test
    void onlyAdministratorsChangeLogSettings() throws Exception {
        assertEquals(422, assertThrows(ApiException.class, () -> DashboardService.requireLogAccess(fake.viewer())).status);
        DashboardService.requireLogAccess(fake.owner());
        fake.grant(0, Permission.ADMINISTRATOR);
        DashboardService.requireLogAccess(fake.viewer());
    }

    @Test
    void countChannelNeedsTheViewersOwnPermission() throws Exception {
        // 볼 수는 있지만 관리할 수 없는 채널: 켜기 · 제목 바꾸기 · 끄기 모두 안 됨
        assertTrue(countProblems(null, 130L).get(0).contains("멤버 수 채널"));
        assertEquals(1, countProblems("130", 130L).size());
        assertEquals(1, countProblems("130", null).size());
        // "연결"이 없으면 관리할 수도 없음
        fake.grant(130, Permission.MANAGE_CHANNEL);
        countProblems(null, 130L);

        fake.grant(130, Permission.MANAGE_CHANNEL, Permission.VOICE_CONNECT);
        DashboardService.checkCountChannelAccess(fake.viewer(), null, 130L);
        DashboardService.checkCountChannelAccess(fake.viewer(), "130", null);
        // 관리할 수 없는 채널에서 옮겨 올 수 없고, 볼 수 없는 채널의 이름은 드러나지 않음
        List<String> moving = countProblems("131", 130L);
        assertEquals(1, moving.size());
        assertFalse(moving.toString().contains("비밀"));
        assertEquals(countProblems(null, 131L), countProblems(null, 999L));
        // 지워진 채널은 누구나 치울 수 있음
        DashboardService.checkCountChannelAccess(fake.viewer(), "999", null);
        DashboardService.checkCountChannelAccess(fake.owner(), "131", 130L);
    }

    private List<String> countProblems(String currentId, Long wantedId) {
        ApiException error = assertThrows(ApiException.class,
                () -> DashboardService.checkCountChannelAccess(fake.viewer(), currentId, wantedId));
        assertEquals(422, error.status);
        return error.problems;
    }

    /** 메시지 카테고리만 켜고 기본 채널에 기록하는 설정 */
    private static LogConfig log(Long defaultChannelId, Set<Long> excluded) {
        LogCategory category = LogCategory.MESSAGE;
        return EMPTY.withDefaultChannel(defaultChannelId).with(category, new LogConfig.CategorySettings(
                true, null, Set.copyOf(category.events()), excluded, true));
    }
}
