package me.mchdf.mcbot.task;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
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
                try {
                    GuildDataManager guildManager = GuildDataManager.getData();
                    guildManager.getGuildList().forEach(id -> {
                        GuildData data = guildManager.fromGuild(id);
                        Guild guild = guildManager.getGuild(id);
                        saveConfigPerGuild(data);
                        saveGuildData(guild);
                        saveCountConfig(data);
                    });
                    LOGGER.debug("Guild Config Data Backup has done.");
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        };
        timer.schedule(timerTask, 1000L, 30000L);
    }

    public void saveConfigPerGuild(GuildData data) {
        try (
                Connection connection = SQLDataSource.getConnection();
                PreparedStatement guild_config = connection.prepareStatement("UPDATE guild_config SET " +
                        "logCh_id=?, " +
                        "msg_delete=?, " +
                        "msg_update=?, " +
                        "exceptionCh_id=?, " +
                        "voiceLogCh_id=?, " +
                        "collect_message=? " +
                        "WHERE guild_id=?;")
        ) {
            guild_config.setString(1, data.getEntryLogChannelID());
            guild_config.setString(2, data.getMessageDeleteLogChannelID());
            guild_config.setString(3, data.getMessageUpdateLogChannelID());
            guild_config.setString(4, data.getFilterExceptionChannelID());
            guild_config.setString(5, data.getVoiceEntryLogChannelID());
            guild_config.setBoolean(6, data.isAllowedCollectMessage());
            guild_config.setString(7, data.getID());
            guild_config.executeUpdate();

        } catch (SQLException e) {
            // 한 길드에서 실패해도 나머지 길드는 계속 저장
            LOGGER.error("guild_config 저장 실패 (guild {})", data.getID(), e);
        }
    }

    public void saveGuildData(Guild guild) {
        int fun_count = GuildDataManager.getData().fromGuild(guild).getFun_count();
        User gOwner = Main.bot.retrieveUserById(guild.getOwnerId()).complete();
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement guild_data = connection.prepareStatement("UPDATE guilds SET " +
                        "name=?, " +
                        "owner=?, " +
                        "owner_name=?, " +
                        "member_count=?, " +
                        "fun_count=? " +
                        "WHERE id=?")
        ) {

            guild_data.setString(1, guild.getName());
            guild_data.setString(2, guild.getOwnerId());
            guild_data.setString(3, gOwner.getName());
            guild_data.setInt(4, guild.getMemberCount());
            guild_data.setInt(5, fun_count);
            guild_data.setString(6, guild.getId());
            guild_data.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void saveCountConfig(GuildData data) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement guild_count = connection.prepareStatement("UPDATE guild_count_member SET " +
                        "channel_id=?, " +
                        "channel_title=?, " +
                        "activation=? " +
                        "WHERE id=?")
        ) {

            guild_count.setString(1, data.getCountChannelID());
            guild_count.setString(2, data.getCountChannelTitle());
            guild_count.setBoolean(3, data.isMemberCountActivate());
            guild_count.setString(4, data.getID());
            guild_count.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}

