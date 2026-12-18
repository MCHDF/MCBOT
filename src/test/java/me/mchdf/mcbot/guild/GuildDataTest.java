package me.mchdf.mcbot.guild;

import org.junit.jupiter.api.Test;

import me.mchdf.mcbot.log.LogConfig;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GuildDataTest {

    @Test
    void logConfigStartsEmptyAndRejectsNull() {
        GuildData data = new GuildData("1");

        assertEquals(LogConfig.defaults(), data.getLogConfig());
        assertEquals(0, data.getLogConfig().enabledCount());
        assertThrows(NullPointerException.class, () -> data.setLogConfig(null));
    }

    @Test
    void countChannelNameUsesTitleAndSingleSpace() {
        GuildData data = new GuildData("guild-id");

        assertEquals("멤버 수 : 12", data.getCountChannelName(12));

        data.setCountChannelTitle("유저 수 : ");
        assertEquals("유저 수 : 34", data.getCountChannelName(34));

        data.setCountChannelTitle("  ");
        assertEquals("멤버 수 : 5", data.getCountChannelName(5));
    }
}
