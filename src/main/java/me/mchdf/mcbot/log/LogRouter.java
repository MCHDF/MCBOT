package me.mchdf.mcbot.log;

import org.jetbrains.annotations.Nullable;

import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import me.mchdf.mcbot.log.LogConfig.CategorySettings;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;

/**
 * 이벤트를 어느 로그 채널에 남길지 정합니다.
 */
public final class LogRouter {

    private LogRouter() {
    }

    /**
     * 이 이벤트를 기록할 로그 채널. 기록하지 않아야 하면 null.
     * <ul>
     *     <li>카테고리가 꺼져 있거나 이벤트를 고르지 않았으면 null</li>
     *     <li>봇의 활동이고 봇 무시가 켜져 있으면 null</li>
     *     <li>이벤트가 일어난 채널이 모두 제외 채널이면 null (채널 이동은 양쪽 모두 제외일 때만)</li>
     *     <li>로그 채널이 사라졌으면 null</li>
     * </ul>
     *
     * @param fromBot 봇(또는 시스템 계정)의 활동인지
     * @param sources 이벤트가 일어난 채널 (없으면 비워 둠)
     */
    public static @Nullable TextChannel target(Guild guild, LogEvent event, boolean fromBot, GuildChannel... sources) {
        GuildData data = GuildDataManager.getData().fromGuild(guild);
        if (data == null) {
            return null;
        }
        LogConfig config = data.getLogConfig();
        CategorySettings settings = config.get(event.category);
        if (!settings.enabled() || !settings.events().contains(event)) {
            return null;
        }
        if (fromBot && settings.ignoreBots()) {
            return null;
        }
        if (sources.length > 0 && allExcluded(settings, sources)) {
            return null;
        }
        Long channelId = config.channelIdFor(event.category);
        return channelId == null ? null : guild.getTextChannelById(channelId);
    }

    private static boolean allExcluded(CategorySettings settings, GuildChannel... sources) {
        for (GuildChannel source : sources) {
            Long parentId = source instanceof ThreadChannel thread ? thread.getParentChannel().getIdLong() : null;
            if (!settings.isExcluded(source.getIdLong(), parentId)) {
                return false;
            }
        }
        return true;
    }
}
