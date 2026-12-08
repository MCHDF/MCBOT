package me.mchdf.mcbot.users;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserDataManagerTest {

    @Test
    void addingUserMoreThanOnceKeepsOneIdInUserList() {
        UserDataManager manager = UserDataManager.getData();
        String userId = UUID.randomUUID().toString();
        UserData initialData = new UserData(userId);
        UserData replacementData = new UserData(userId);

        try {
            manager.addUser(userId, initialData);
            manager.addUser(userId, replacementData);

            assertSame(replacementData, manager.fromUser(userId));
            assertEquals(1, manager.getUserList().stream().filter(userId::equals).count());
        } finally {
            manager.removeUser(userId);
        }
    }

    @Test
    void removingUserRemovesItFromUserListSnapshot() {
        UserDataManager manager = UserDataManager.getData();
        String userId = UUID.randomUUID().toString();
        manager.addUser(userId, new UserData(userId));

        try {
            var userList = manager.getUserList();
            manager.removeUser(userId);

            assertTrue(userList.contains(userId));
            assertFalse(manager.getUserList().contains(userId));
        } finally {
            manager.removeUser(userId);
        }
    }
}
