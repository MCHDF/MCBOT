package me.mchdf.mcbot.commands;

import net.dv8tion.jda.api.entities.channel.ChannelType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GuildInfoTest {

    @Test
    void channelSummaryExcludesCategoriesFromTotal() {
        List<ChannelType> types = List.of(
                ChannelType.CATEGORY, ChannelType.TEXT, ChannelType.TEXT, ChannelType.VOICE, ChannelType.CATEGORY);
        assertEquals("**3**개\n텍스트 2 · 음성 1", GuildInfo.channelSummary(types));
    }

    @Test
    void channelSummaryKeepsFixedOrderRegardlessOfInput() {
        List<ChannelType> types = List.of(ChannelType.FORUM, ChannelType.VOICE, ChannelType.NEWS, ChannelType.TEXT);
        assertEquals("**4**개\n텍스트 1 · 음성 1 · 공지 1 · 포럼 1", GuildInfo.channelSummary(types));
    }

    @Test
    void channelSummaryGroupsUnlabeledTypesAsOther() {
        List<ChannelType> types = List.of(ChannelType.TEXT, ChannelType.UNKNOWN);
        assertEquals("**2**개\n텍스트 1 · 기타 1", GuildInfo.channelSummary(types));
    }

    @Test
    void channelSummaryWithNoChannelsShowsZero() {
        assertEquals("**0**개", GuildInfo.channelSummary(List.of(ChannelType.CATEGORY)));
    }

    @Test
    void memberSummaryOmitsOnlineCountWhenUnavailable() {
        assertEquals("**120**명", GuildInfo.memberSummary(120, null));
        assertEquals("**120**명\n접속 중 약 35명", GuildInfo.memberSummary(120, 35));
    }
}
