package me.mchdf.mcbot.guild;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.database.SQLQuery;
import net.dv8tion.jda.api.events.guild.GuildLeaveEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class GuildExit extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(GuildExit.class);

    @Override
    public void onGuildLeave(GuildLeaveEvent event) {
        SQLQuery.deleteGuild(event.getGuild());
        GuildManager.getData().removeGuildData(event.getGuild());
        LOGGER.info("봇이 길드에서 퇴장됨 (" + event.getGuild().getName() + ")");
    }
}
