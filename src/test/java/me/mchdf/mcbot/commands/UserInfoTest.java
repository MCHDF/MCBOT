package me.mchdf.mcbot.commands;

import net.dv8tion.jda.api.OnlineStatus;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserInfoTest {

    @Test
    void roleSummaryShowsPlaceholderWhenEmpty() {
        assertEquals("없음", UserInfo.roleSummary(List.of()));
    }

    @Test
    void roleSummaryJoinsAllRolesUnderLimit() {
        assertEquals("<@&1> <@&2>", UserInfo.roleSummary(List.of("<@&1>", "<@&2>")));
    }

    @Test
    void roleSummaryTruncatesAndStaysWithinFieldLimit() {
        List<String> roles = new ArrayList<>();
        for (int i = 0; i < UserInfo.MAX_ROLES_SHOWN + 3; i++) {
            roles.add("<@&1234567890123456789>");
        }
        String summary = UserInfo.roleSummary(roles);
        assertTrue(summary.endsWith(" +3개"));
        assertTrue(summary.length() <= 1024);
    }

    @Test
    void timestampUsesDateAndRelativeFormats() {
        OffsetDateTime time = OffsetDateTime.of(2024, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC);
        assertEquals("<t:1704067200:D> (<t:1704067200:R>)", UserInfo.timestamp(time));
    }

    @Test
    void statusLabelTreatsInvisibleAsOffline() {
        assertEquals("오프라인", UserInfo.statusLabel(OnlineStatus.INVISIBLE));
        assertEquals("온라인", UserInfo.statusLabel(OnlineStatus.ONLINE));
    }

    @Test
    void canViewAlwaysAllowsSelf() {
        assertTrue(UserInfo.canView(true, false));
        assertTrue(UserInfo.canView(true, true));
    }

    @Test
    void canViewOthersOnlyWhenGuildAllows() {
        assertTrue(UserInfo.canView(false, true));
        assertFalse(UserInfo.canView(false, false));
    }
}
