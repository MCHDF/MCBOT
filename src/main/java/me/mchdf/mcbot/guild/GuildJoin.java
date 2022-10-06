package me.mchdf.mcbot.guild;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.database.SQLQuery;
import net.dv8tion.jda.api.events.guild.GuildJoinEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class GuildJoin extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(GuildJoin.class);

    @Override
    public void onGuildJoin(GuildJoinEvent event) {
        SQLQuery.cacheGuild(event.getGuild());
        GuildData guildData = new GuildData(event.getGuild());
        GuildManager.getData().addGuild(event.getGuild(), guildData);
        LOGGER.info("봇이 새로운 길드에 가입됨. ('" + event.getGuild().getName() + "')");
    }
}
