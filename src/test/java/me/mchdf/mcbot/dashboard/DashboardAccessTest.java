package me.mchdf.mcbot.dashboard;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import me.mchdf.mcbot.dashboard.DashboardAccess.Viewer;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.exceptions.ErrorResponseException;
import net.dv8tion.jda.api.requests.ErrorResponse;
import net.dv8tion.jda.api.requests.Response;
import net.dv8tion.jda.api.requests.restaction.CacheRestAction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DashboardAccessTest {

    @Test
    void grantsApplyByUserOrByRole() {
        AccessGrants grants = new AccessGrants(Set.of(10L), Set.of(1L));
        assertTrue(grants.allows(1, List.of()));
        assertTrue(grants.allows(2, List.of(9L, 10L)));
        assertFalse(grants.allows(2, List.of(9L)));
        assertFalse(grants.allows(2, List.of()));
        // 역할 ID와 유저 ID는 서로 섞이지 않는다.
        assertFalse(grants.allows(10, List.of(1L)));
    }

    @Test
    void nobodyIsAllowedWithoutGrants() {
        assertTrue(AccessGrants.NONE.isEmpty());
        assertFalse(AccessGrants.NONE.allows(1, List.of(10L)));
    }

    @Test
    void readsIdsWithoutDuplicates() throws Exception {
        assertEquals(Set.of(1L, 2L), read("{\"roleIds\":[\"1\",\"2\",\"1\"]}", 2));
        assertEquals(Set.of(), read("{\"roleIds\":[]}", 2));
    }

    @Test
    void rejectsMalformedIds() {
        for (String body : List.of("{}", "{\"roleIds\":null}", "{\"roleIds\":\"1\"}", "{\"roleIds\":[1]}",
                "{\"roleIds\":[null]}", "{\"roleIds\":[\"abc\"]}", "{\"roleIds\":[\"99999999999999999999\"]}")) {
            assertEquals(400, assertThrows(ApiException.class, () -> read(body, 5), body).status, body);
        }
    }

    @Test
    void rejectsTooManyIds() {
        assertEquals(422, assertThrows(ApiException.class, () -> read("{\"roleIds\":[\"1\",\"2\",\"3\"]}", 2)).status);
    }

    @Test
    void onlyNumbersInRangeAreSearchedAsIds() {
        for (String id : List.of("46878193118255513", "468781931182555136", "1207669199913226271", "8999999999999999999")) {
            assertTrue(DashboardAccess.isUserId(id), id);
            Long.parseLong(id);
        }
        for (String name : List.of("9999999999999999999", "1234", "별빛", "46878193118255513a", "12345678901234567890")) {
            assertFalse(DashboardAccess.isUserId(name), name);
        }
    }

    // ------------------------------------------------------------------ 누가 들어올 수 있는지

    private static final long USER = 7;
    /** 멤버를 물어본 길드 */
    private final List<Long> asked = new ArrayList<>();

    @Test
    void administratorsManageTheGuildWithoutGrants() throws Exception {
        // 허락한 목록(DB)을 읽지 않고 들어간다.
        DashboardAccess access = access(guild(1, 99, member(true)));
        Viewer viewer = access.viewer(1, USER);
        assertTrue(viewer.isAdministrator());
        assertEquals(1, viewer.guild().getIdLong());
    }

    @Test
    void administratorsDoNotManageTheAccessList() {
        DashboardAccess access = access(guild(1, 99, member(true)));
        assertEquals("not_owner", assertThrows(ApiException.class, () -> access.owned(1, USER)).code);
    }

    @Test
    void peopleOutsideTheGuildAreRefused() {
        DashboardAccess access = access(guild(1, 99, null));
        assertEquals("no_access", assertThrows(ApiException.class, () -> access.viewer(1, USER)).code);
    }

    @Test
    void listsOwnedAdministeredAndGrantedGuilds() {
        DashboardAccess access = access(
                guild(1, USER, null),
                guild(2, 99, member(true)),
                guild(3, 99, member(false, 10)),
                guild(4, 99, member(false)),
                guild(5, 99, null),
                guild(6, 99, member(true)));
        Map<Long, AccessGrants> grants = Map.of(3L, new AccessGrants(Set.of(10L), Set.of()));

        // 4, 5: 웹이 관리자라고 알려 와도 봇이 본 권한이 아니면 빠진다.
        assertEquals(List.of(1L, 2L, 3L), ids(access.managedGuilds(USER, Set.of(2L, 4L, 5L, 404L), grants)));
        // 소유한 길드와, 확인할 이유가 없는 6은 Discord에 묻지 않는다.
        assertEquals(Set.of(2L, 3L, 4L, 5L), Set.copyOf(asked));
    }

    private static List<Long> ids(List<Viewer> viewers) {
        return viewers.stream().map(viewer -> viewer.guild().getIdLong()).toList();
    }

    private static DashboardAccess access(Guild... guilds) {
        return new DashboardAccess(FakeGuild.stub(JDA.class, (method, args) -> switch (method) {
            case "getGuilds" -> List.of(guilds);
            case "getGuildById" -> List.of(guilds).stream().filter(guild -> args[0].equals(guild.getIdLong())).findFirst().orElse(null);
            default -> throw new UnsupportedOperationException(method);
        }));
    }

    /** @param member 서버에 없으면 null */
    private Guild guild(long id, long ownerId, Member member) {
        return FakeGuild.stub(Guild.class, (method, args) -> switch (method) {
            case "getIdLong" -> id;
            case "getOwnerIdLong" -> ownerId;
            case "hashCode" -> Long.hashCode(id);
            case "equals" -> args[0] instanceof Guild other && other.getIdLong() == id;
            case "retrieveMemberById" -> {
                asked.add(id);
                yield lookup(member);
            }
            default -> throw new UnsupportedOperationException(method);
        });
    }

    private static CacheRestAction<?> lookup(Member member) {
        CacheRestAction<?>[] self = new CacheRestAction<?>[1];
        self[0] = FakeGuild.stub(CacheRestAction.class, (method, args) -> switch (method) {
            case "timeout" -> self[0];
            case "submit" -> member != null ? CompletableFuture.completedFuture(member)
                    : CompletableFuture.failedFuture(ErrorResponseException.create(ErrorResponse.UNKNOWN_MEMBER,
                            new Response(null, 404, "", -1, Set.of())));
            default -> throw new UnsupportedOperationException(method);
        });
        return self[0];
    }

    private static Member member(boolean administrator, long... roleIds) {
        List<Role> roles = new ArrayList<>();
        for (long roleId : roleIds) {
            roles.add(FakeGuild.stub(Role.class, (method, args) -> roleId));
        }
        return FakeGuild.stub(Member.class, (method, args) -> switch (method) {
            case "getIdLong" -> USER;
            case "getRoles" -> roles;
            case "hasPermission" -> administrator && List.of((Permission[]) args[0]).equals(List.of(Permission.ADMINISTRATOR));
            default -> throw new UnsupportedOperationException(method);
        });
    }

    private static Set<Long> read(String json, int max) throws ApiException {
        JsonObject body = JsonParser.parseString(json).getAsJsonObject();
        return DashboardAccess.readIds(body, "roleIds", max, "역할");
    }
}
