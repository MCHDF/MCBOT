package me.mchdf.mcbot.xp;

import me.mchdf.mcbot.users.UserData;
import me.mchdf.mcbot.users.UserDataManager;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class XPManagerTest {

    private static UserData register(int level, int xp) {
        String id = UUID.randomUUID().toString();
        UserData data = new UserData(id);
        data.setLevel(level);
        data.setXP(xp);
        UserDataManager.getData().addUser(id, data);
        return data;
    }

    @Test
    void checkLevelUpDoesNotGrantXp() {
        UserData data = register(1, 100);
        try {
            XPManager.checkLevelUP(data.getId());

            assertEquals(1, data.getLevel());
            assertEquals(100, data.getXP());
        } finally {
            UserDataManager.getData().removeUser(data.getId());
        }
    }

    @Test
    void checkLevelUpCarriesOverRemainingXpAcrossSeveralLevels() {
        // 1레벨 300 + 2레벨 600 = 900, 남는 XP 50
        UserData data = register(1, 950);
        try {
            XPManager.checkLevelUP(data.getId());

            assertEquals(3, data.getLevel());
            assertEquals(50, data.getXP());
        } finally {
            UserDataManager.getData().removeUser(data.getId());
        }
    }

    @Test
    void checkLevelUpRepairsLevelBelowOne() {
        UserData data = register(0, 10);
        try {
            XPManager.checkLevelUP(data.getId());

            assertEquals(1, data.getLevel());
            assertEquals(10, data.getXP());
        } finally {
            UserDataManager.getData().removeUser(data.getId());
        }
    }

    @Test
    void addChatXpGrantsThreeOrFourXp() {
        UserData data = register(1, 0);
        try {
            XPManager.addChatXP(data.getId());

            assertTrue(data.getXP() == 3 || data.getXP() == 4, "xp=" + data.getXP());
        } finally {
            UserDataManager.getData().removeUser(data.getId());
        }
    }

    @Test
    void unknownUserIsIgnored() {
        XPManager.checkLevelUP("missing-" + UUID.randomUUID());
        XPManager.addChatXP("missing-" + UUID.randomUUID());
    }

    @Test
    void totalXpAddsUpRequiredXpOfPassedLevels() {
        assertEquals(0, XPManager.totalXP(1, 0));
        assertEquals(120, XPManager.totalXP(1, 120));
        // 1레벨 300 + 2레벨 600 = 900
        assertEquals(950, XPManager.totalXP(3, 50));
        // 레벨이 1보다 작게 저장된 유저도 1레벨로 본다.
        assertEquals(10, XPManager.totalXP(0, 10));
    }

    @Test
    void rankCountsOnlyUsersStrictlyAhead() {
        // 다른 테스트의 유저와 섞이지 않도록 아주 높은 레벨을 쓴다.
        UserData first = register(9002, 10);
        UserData second = register(9001, 500);
        UserData tied = register(9001, 500);
        try {
            assertEquals(1, XPManager.rankOf(first.getLevel(), first.getXP()));
            assertEquals(2, XPManager.rankOf(second.getLevel(), second.getXP()));
            assertEquals(2, XPManager.rankOf(tied.getLevel(), tied.getXP()));
            assertEquals(4, XPManager.rankOf(9001, 499));

            var top = XPManager.topUsers(3);
            assertEquals(first.getId(), top.get(0).getId());
            assertEquals(3, top.size());
            // 같은 값이면 ID 순서로 고정된다.
            assertTrue(top.get(1).getId().compareTo(top.get(2).getId()) < 0);
        } finally {
            UserDataManager.getData().removeUser(first.getId());
            UserDataManager.getData().removeUser(second.getId());
            UserDataManager.getData().removeUser(tied.getId());
        }
    }
}
