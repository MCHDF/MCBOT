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
}
