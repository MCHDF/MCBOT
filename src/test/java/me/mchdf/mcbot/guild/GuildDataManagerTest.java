package me.mchdf.mcbot.guild;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuildDataManagerTest {

    @Test
    void replacingAndRemovingGuildKeepsGuildListInSync() {
        GuildDataManager manager = GuildDataManager.getData();
        String guildId = UUID.randomUUID().toString();
        GuildData initialData = new GuildData(guildId);
        GuildData replacementData = new GuildData(guildId);

        try {
            manager.addGuild(guildId, initialData);
            manager.addGuild(guildId, replacementData);

            assertSame(replacementData, manager.fromGuild(guildId));
            assertEquals(1, manager.getGuildList().stream().filter(guildId::equals).count());

            manager.removeGuildData(guildId);

            assertFalse(manager.contains(guildId));
            assertFalse(manager.getGuildList().contains(guildId));
        } finally {
            manager.removeGuildData(guildId);
        }
    }

    @Test
    void guildListIsASnapshotOfTheManagedGuilds() {
        GuildDataManager manager = GuildDataManager.getData();
        String guildId = UUID.randomUUID().toString();
        manager.addGuild(guildId, new GuildData(guildId));

        try {
            var guildList = manager.getGuildList();
            manager.removeGuildData(guildId);

            assertTrue(guildList.contains(guildId));
            assertFalse(manager.getGuildList().contains(guildId));
        } finally {
            manager.removeGuildData(guildId);
        }
    }
}
