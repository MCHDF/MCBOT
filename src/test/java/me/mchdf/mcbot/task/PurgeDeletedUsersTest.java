package me.mchdf.mcbot.task;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PurgeDeletedUsersTest {

    @Test
    void deletedAccountHasGeneratedNameAndNoProfile() {
        assertTrue(PurgeDeletedUsers.isDeleted("deleted_user_3b8be15f730e", null, null));
    }

    @Test
    void ordinaryUsersAreNotDeleted() {
        assertFalse(PurgeDeletedUsers.isDeleted("starcat", "별빛고양이", "a1b2c3"));
        assertFalse(PurgeDeletedUsers.isDeleted("starcat", null, null));
        assertFalse(PurgeDeletedUsers.isDeleted(null, null, null));
    }

    @Test
    void lookalikeNamesAreNotDeleted() {
        // 이름만 비슷하고 프로필이 남아 있는 계정
        assertFalse(PurgeDeletedUsers.isDeleted("deleted_user_3b8be15f730e", "장난", null));
        assertFalse(PurgeDeletedUsers.isDeleted("deleted_user_3b8be15f730e", null, "a1b2c3"));
        // 형식이 다른 이름
        assertFalse(PurgeDeletedUsers.isDeleted("deleted_user_", null, null));
        assertFalse(PurgeDeletedUsers.isDeleted("deleted_user_3b8be15f730e1", null, null));
        assertFalse(PurgeDeletedUsers.isDeleted("deleted_user_XYZ8be15f730", null, null));
        assertFalse(PurgeDeletedUsers.isDeleted("my_deleted_user_3b8be15f730e", null, null));
    }

    @Test
    void removalLimitIsTenPercentButAtLeastTwentyFive() {
        assertEquals(25, PurgeDeletedUsers.maxRemovals(0));
        assertEquals(25, PurgeDeletedUsers.maxRemovals(259));
        assertEquals(100, PurgeDeletedUsers.maxRemovals(1000));
    }
}
