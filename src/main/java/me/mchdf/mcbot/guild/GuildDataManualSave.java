package me.mchdf.mcbot.guild;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class GuildDataManualSave extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(GuildDataManualSave.class);

    @Override
    public void onMessageReceived(@NotNull MessageReceivedEvent event) {
        if (event.getMessage().getContentDisplay().equals(".gsave")) {
            if (!event.getAuthor().getId().equals(Config.OWNER_ID)) {
                return;
            }
            manualSave();
        }
    }

    public void manualSave() {
        try (
                final Connection connection = SQLDataSource.getConnection();
                // 로그 채널은 guild_log_channels에 즉시 저장되므로 여기서 다루지 않음
                PreparedStatement guild_config = connection.prepareStatement("UPDATE guild_config SET collect_message=? WHERE guild_id=?");
                PreparedStatement guild_data = connection.prepareStatement("UPDATE guilds SET " +
                        "name=?, " +
                        "owner=?, " +
                        "owner_name=?, " +
                        "member_count=?, " +
                        "fun_count=? " +
                        "WHERE id=?");
                PreparedStatement guild_count = connection.prepareStatement("UPDATE guild_count_member SET " +
                        "channel_id=?, " +
                        "channel_title=?, " +
                        "activation=? " +
                        "WHERE id=?")

        ) {
            LOGGER.info("Guild Data Saving to MCBOT Database..");
            GuildDataManager guildManager = GuildDataManager.getData();
            for (String id : guildManager.getGuildList()) {
                GuildData data = guildManager.fromGuild(id);
                Guild guild = guildManager.getGuild(id);
                // 봇이 이미 나간 길드
                if (data == null || guild == null) {
                    LOGGER.warn("봇이 들어가 있지 않은 길드라 저장하지 않음 (guild {})", id);
                    continue;
                }
                User gOwner = Main.bot.retrieveUserById(guild.getOwnerId()).complete();
                guild_config.setBoolean(1, data.isAllowedCollectMessage());
                guild_config.setString(2, data.getID());
                guild_config.executeUpdate();

                guild_data.setString(1, guild.getName());
                guild_data.setString(2, guild.getOwnerId());
                guild_data.setString(3, gOwner.getName());
                guild_data.setInt(4, guild.getMemberCount());
                guild_data.setInt(5, data.getFun_count());
                guild_data.setString(6, guild.getId());
                guild_data.executeUpdate();

                guild_count.setString(1, data.getCountChannelID());
                guild_count.setString(2, data.getCountChannelTitle());
                guild_count.setBoolean(3, data.isMemberCountActivate());
                guild_count.setString(4, guild.getId());
                guild_count.executeUpdate();
            }
            LOGGER.info("Guild Data Save Done!");
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
