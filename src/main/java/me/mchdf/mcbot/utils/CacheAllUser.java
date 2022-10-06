package me.mchdf.mcbot.utils;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.guild.GuildManager;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.entities.Guild;

public class CacheAllUser {
    
    private static JDA bot = Main.bot;
    private static final Logger LOGGER = LoggerFactory.getLogger(CacheAllUser.class);
    
    public static void cacheStart() {
        GuildManager.getData().getGuilds().forEach(g -> {
            Guild guild = bot.getGuildById(g);
            LOGGER.info(guild.getName());
        });
    }
}
