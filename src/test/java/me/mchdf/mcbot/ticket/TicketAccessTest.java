package me.mchdf.mcbot.ticket;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;

import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TicketAccessTest {

    private static final long GUILD = 1;
    /** 역할의 ID가 클수록 서버의 역할 순서에서 위에 있다. */
    private static final long LOWER = 5;
    private static final long CREATOR = 10;
    private static final long STAFF = 20;
    private static final long MENTION = 30;
    private static final long DELETED = 40;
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
    void disabledOrDeletedButtonsCannotOpenTickets() {
        TicketButton disabled = new TicketButton(7, false, "버튼", null, "제목", "내용", Set.of(), "SUPPORT");
        assertNull(TicketAccess.buttonDenial(SUPPORT, "ticket:open:7"));
        // 봇이 고치지 못하는 예전 안내문의 버튼도 막는다.
        for (String id : List.of("ticket:open:7", "ticket:confirm:7", "btn:manage:ticket-support")) {
            assertNotNull(TicketAccess.buttonDenial(disabled, id), id);
        }
        assertEquals(TicketAccess.missingButton("ticket:open:9"), TicketAccess.buttonDenial(null, "ticket:open:9"));
    }

    @Test
    void panelGraysOutDisabledButtons() {
        TicketButton disabled = new TicketButton(9, false, "꺼짐", null, "제목", "내용", Set.of(), null);
        TicketConfig on = new TicketConfig(true, "제목", "내용", List.of(SUPPORT, disabled), null, null, Set.of(), Set.of(), null);
        TicketConfig off = new TicketConfig(false, "제목", "내용", List.of(SUPPORT, disabled), null, null, Set.of(), Set.of(), null);
        assertEquals(List.of(false, true), disabledStates(on));
        assertEquals(List.of(true, true), disabledStates(off));
    }

    private static List<Boolean> disabledStates(TicketConfig config) {
        return TicketPanels.buttons(config).get(0).getButtons().stream().map(Button::isDisabled).toList();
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
        assertNull(TicketAccess.denial(config(true, Set.of()), GUILD, List.of(), false));
    }

    @Test
    void creatorRoleIsRequiredWhenConfigured() {
        TicketConfig config = config(true, Set.of(CREATOR));
        assertNull(TicketAccess.denial(config, GUILD, List.of(5L, CREATOR), false));
        assertTrue(TicketAccess.denial(config, GUILD, List.of(5L), false).contains("<@&10>"));
    }

    @Test
    void creatorRoleIsTheMinimum() {
        // 고른 역할(CREATOR) 없이 더 높은 역할만 가진 멤버
        TicketConfig config = config(true, Set.of(CREATOR));
        assertNull(TicketAccess.denial(config, member(false, STAFF)));
        assertNull(TicketAccess.denial(config, member(false, CREATOR)));
        assertTrue(TicketAccess.denial(config, member(false, LOWER)).contains("<@&10>"));
        assertTrue(TicketAccess.denial(config, member(false)).contains("<@&10>"));
    }

    @Test
    void lowestCreatorRoleIsTheMinimum() {
        TicketConfig config = config(true, Set.of(CREATOR, MENTION));
        assertNull(TicketAccess.denial(config, member(false, STAFF)));
        assertTrue(TicketAccess.denial(config, member(false, LOWER)) != null);
    }

    @Test
    void administratorCanAlwaysCreateWhileEnabled() {
        assertNull(TicketAccess.denial(config(true, Set.of(CREATOR)), member(true)));
        // 고른 역할이 모두 삭제돼도 관리자는 막히지 않고, 다른 멤버에게 열리지도 않는다.
        assertNull(TicketAccess.denial(config(true, Set.of(DELETED)), member(true)));
        assertTrue(TicketAccess.denial(config(true, Set.of(DELETED)), member(false, MENTION)) != null);
        assertTrue(TicketAccess.denial(config(false, Set.of()), member(true)) != null);
        assertTrue(TicketAccess.denial(null, member(true)) != null);
    }

    @Test
    void everyoneAsCreatorRoleMeansAnyone() {
        assertNull(TicketAccess.denial(config(true, Set.of(GUILD)), GUILD, List.of(), false));
    }

    @Test
    void unreadableOrDisabledConfigIsDenied() {
        String unreadable = TicketAccess.denial(null, GUILD, List.of(), false);
        String disabled = TicketAccess.denial(config(false, Set.of()), GUILD, List.of(), false);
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
        return new TicketButton(id, true, "버튼", null, "제목", "내용", mentionRoleIds, legacyType);
    }

    private static Member member(boolean administrator, long... roleIds) {
        Guild guild = stub(Guild.class, (method, args) -> switch (method) {
            case "getIdLong" -> GUILD;
            case "getRoleById" -> (long) args[0] == DELETED ? null : role((long) args[0]);
            default -> throw new UnsupportedOperationException(method);
        });
        return stub(Member.class, (method, args) -> switch (method) {
            case "getGuild" -> guild;
            case "getRoles" -> Arrays.stream(roleIds).mapToObj(TicketAccessTest::role).toList();
            case "hasPermission" -> administrator;
            default -> throw new UnsupportedOperationException(method);
        });
    }

    private static Role role(long id) {
        return stub(Role.class, (method, args) -> switch (method) {
            case "getIdLong" -> id;
            case "compareTo" -> Long.compare(id, ((Role) args[0]).getIdLong());
            default -> throw new UnsupportedOperationException(method);
        });
    }

    private static <T> T stub(Class<T> type, BiFunction<String, Object[], Object> handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, args) -> handler.apply(method.getName(), args)));
    }
}
