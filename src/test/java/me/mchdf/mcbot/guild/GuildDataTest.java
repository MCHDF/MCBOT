package me.mchdf.mcbot.guild;

import org.junit.jupiter.api.Test;

import me.mchdf.mcbot.log.LogConfig;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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

    @Test
    void dashboardTitleFallsBackToTheTitleUsedBeforeTurningOff() {
        GuildData data = new GuildData("guild-id");
        assertEquals(GuildData.DEFAULT_COUNT_CHANNEL_TITLE, data.getCountChannelTitleOrLast());

        data.setCountChannelTitle(" 유저 수 : ");
        assertEquals("유저 수 :", data.getCountChannelTitleOrLast());

        // 끌 때: 쓰던 제목을 기억하고 지금 제목은 지워짐
        data.setLastCountChannelTitle(data.getCountChannelTitleOrLast());
        data.removeCountChannelTitle();
        assertEquals("유저 수 :", data.getCountChannelTitleOrLast());

        // 다시 켜서 제목을 바꾸면 지금 제목이 먼저
        data.setCountChannelTitle("인원 :");
        assertEquals("인원 :", data.getCountChannelTitleOrLast());

        data.setLastCountChannelTitle("   ");
        assertNull(data.getLastCountChannelTitle());
    }
}
