package me.mchdf.mcbot.dashboard;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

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

    private static Set<Long> read(String json, int max) throws ApiException {
        JsonObject body = JsonParser.parseString(json).getAsJsonObject();
        return DashboardAccess.readIds(body, "roleIds", max, "역할");
    }
}
