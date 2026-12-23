package me.mchdf.mcbot.database.query;

import org.junit.jupiter.api.Test;

import me.mchdf.mcbot.guild.GuildData;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MCGuildTest {

    @Test
    void countChannelOfAGuildTheBotLeftIsSkipped() {
        assertFalse(MCGuild.applyCountChannel(null, "10", "멤버 수 :", true));
    }

    @Test
    void countChannelIsApplied() {
        GuildData data = new GuildData("1");
        assertTrue(MCGuild.applyCountChannel(data, "10", "유저 수 :", true));
        assertEquals("10", data.getCountChannelID());
        assertEquals("유저 수 : 3", data.getCountChannelName(3));
        assertTrue(data.isMemberCountActivate());
    }
}
