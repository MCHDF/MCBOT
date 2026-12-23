package me.mchdf.mcbot.ticket;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TicketAccessTest {

    private static final long GUILD = 1;
    private static final long CREATOR = 10;
    private static final long STAFF = 20;
    private static final long MENTION = 30;
    private static final TicketButton SUPPORT = button(7, "SUPPORT", Set.of(MENTION));
    private static final TicketButton CUSTOM = button(8, null, Set.of());

    @Test
    void openButtonIsFoundById() {
        TicketConfig config = config(true, Set.of());
        assertEquals(SUPPORT, TicketAccess.find(config, "ticket:open:7"));
        assertEquals(CUSTOM, TicketAccess.find(config, "ticket:confirm:8"));
        assertNull(TicketAccess.find(config, "ticket:open:9"));
    }

    @Test
    void legacyButtonIsConnectedByType() {
        TicketConfig config = config(true, Set.of());
        assertTrue(TicketAccess.isOpenButton("btn:manage:ticket-support"));
        assertEquals(SUPPORT, TicketAccess.find(config, "btn:manage:ticket-support"));
        assertNull(TicketAccess.find(config, "btn:manage:ticket-chat"));
        assertNotEquals(TicketAccess.missingButton("btn:manage:ticket-chat"), TicketAccess.missingButton("ticket:open:9"));
        // 닫기 버튼은 이름이 비슷하지만 안내문의 버튼이 아니다.
        assertFalse(TicketAccess.isOpenButton("btn:manage:ticket-close"));
    }

    @Test
    void malformedButtonIdIsNotAButton() {
        for (String id : List.of("ticket:open:", "ticket:open:abc", "ticket:open:99999999999999999999", "ticket:open:0", "dice")) {
            assertEquals(TicketButton.NEW, TicketAccess.buttonId(id));
        }
        // 저장하지 않은 버튼(번호 0)이 걸리지 않아야 한다.
        assertNull(TicketAccess.find(TicketConfig.defaults(), "ticket:open:0"));
    }

    @Test
    void anyoneCanCreateWithoutCreatorRoles() {
        assertNull(TicketAccess.denial(config(true, Set.of()), GUILD, List.of()));
    }

    @Test
    void creatorRoleIsRequiredWhenConfigured() {
        TicketConfig config = config(true, Set.of(CREATOR));
        assertNull(TicketAccess.denial(config, GUILD, List.of(5L, CREATOR)));
        assertTrue(TicketAccess.denial(config, GUILD, List.of(5L)).contains("<@&10>"));
    }

    @Test
    void everyoneAsCreatorRoleMeansAnyone() {
        assertNull(TicketAccess.denial(config(true, Set.of(GUILD)), GUILD, List.of()));
    }

    @Test
    void unreadableOrDisabledConfigIsDenied() {
        String unreadable = TicketAccess.denial(null, GUILD, List.of());
        String disabled = TicketAccess.denial(config(false, Set.of()), GUILD, List.of());
        assertTrue(unreadable != null && disabled != null && !unreadable.equals(disabled));
    }

    @Test
    void moderatorStaffAndMentionedRolesCanClose() {
        TicketConfig config = config(true, Set.of(CREATOR));
        assertTrue(TicketAccess.canClose(true, List.of(), null, null));
        assertTrue(TicketAccess.canClose(false, List.of(STAFF), config, 8L));
        assertTrue(TicketAccess.canClose(false, List.of(MENTION), config, 7L));
        assertFalse(TicketAccess.canClose(false, List.of(MENTION), config, 8L));
        assertFalse(TicketAccess.canClose(false, List.of(CREATOR), config, 7L));
        assertFalse(TicketAccess.canClose(false, List.of(STAFF), null, 7L));
    }

    @Test
    void deletedButtonLeavesOnlyModeratorAndStaff() {
        TicketConfig config = config(true, Set.of());
        for (Long deleted : new Long[]{99L, null}) {
            assertFalse(TicketAccess.canClose(false, List.of(MENTION), config, deleted));
            assertTrue(TicketAccess.canClose(false, List.of(STAFF), config, deleted));
            assertTrue(TicketAccess.canClose(true, List.of(), config, deleted));
        }
    }

    private static TicketConfig config(boolean enabled, Set<Long> creators) {
        return new TicketConfig(enabled, "제목", "내용", List.of(SUPPORT, CUSTOM), null, null, creators, Set.of(STAFF), null);
    }

    private static TicketButton button(long id, String legacyType, Set<Long> mentionRoleIds) {
        return new TicketButton(id, "버튼", null, "제목", "내용", mentionRoleIds, legacyType);
    }
}
