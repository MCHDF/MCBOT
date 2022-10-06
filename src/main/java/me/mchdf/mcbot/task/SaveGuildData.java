package me.mchdf.mcbot.task;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildManager;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Timer;
import java.util.TimerTask;

public class SaveGuildData {

    private static final Logger LOGGER = LoggerFactory.getLogger(SaveGuildData.class);
    
    public void run() {

        Timer timer = new Timer(true);
        TimerTask timerTask = new TimerTask() {
            public void run() {
                GuildManager guildManager = GuildManager.getData();
                guildManager.getGuilds().forEach(id -> {
                    GuildData data = guildManager.getGuildData(id);
                    Guild guild = guildManager.getGuild(id);
                    User gOwner = Main.bot.retrieveUserById(guild.getOwnerId()).complete();
                    // TODO 개선
                    try (
                        final Connection connection = SQLDataSource.getConnection();
                        PreparedStatement guild_config = connection.prepareStatement("UPDATE guild_config SET " +
                                "logCh_id=?, " +
                                "countCh_id=?, " +
                                "countCh_title=?, " +
                                "msg_delete=?, " +
                                "msg_update=?, " +
                                "exceptionCh_id=?, " +
                                "collect_message=? " +
                                "WHERE guild_id=?;");
                        PreparedStatement guild_data = connection.prepareStatement("UPDATE guilds SET " +
                            "name=?, " +
                            "owner=?, " +
                            "owner_name=?, " +
                            "member_count=? " +
                            "WHERE id=?");
                    ) {
                        guild_config.setString(1, data.getLogChannelID());
                        guild_config.setString(2, data.getCountChannelID());
                        guild_config.setString(3, data.getCountChannelTitle());
                        guild_config.setString(4, data.getMessageDeleteLogChannelID());
                        guild_config.setString(5, data.getMessageUpdateLogChannelID());
                        guild_config.setString(6, data.getFilterExceptionChannelID());
                        guild_config.setBoolean(7, data.isAllowedCollectMessage());
                        guild_config.setString(8, data.getID());
                        guild_config.executeUpdate();
                        guild_data.setString(1, guild.getName());
                        guild_data.setString(2, guild.getOwnerId());
                        guild_data.setString(3, gOwner.getName());
                        guild_data.setInt(4, guild.getMemberCount());
                        guild_data.setString(5, guild.getId());
                        guild_data.executeUpdate();
                    } catch (SQLException e) {
                        e.printStackTrace();
                    }
                });
                LOGGER.debug("Guild Config Backup is done.");
                LOGGER.debug("Guild Information Backup is done.");
            }
        };
        timer.schedule(timerTask, 1000L, 60000L);
    }
}


