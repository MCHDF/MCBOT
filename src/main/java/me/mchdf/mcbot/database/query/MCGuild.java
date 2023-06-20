package me.mchdf.mcbot.database.query;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MCGuild {

    private static final Logger LOGGER = LoggerFactory.getLogger(MCGuild.class);

    public static void initialize() {
        GuildDataManager guildManager = GuildDataManager.getData();
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("SELECT * FROM guild_config;", ResultSet.TYPE_SCROLL_INSENSITIVE, ResultSet.CONCUR_UPDATABLE);
                PreparedStatement countChState = connection.prepareStatement("SELECT * FROM guild_count_member");
                PreparedStatement guilds = connection.prepareStatement("SELECT * FROM guilds;")
        ) {
            ResultSet gRs = guilds.executeQuery();
            ResultSet rs = statement.executeQuery();
            ResultSet countCh = countChState.executeQuery();
            int count = SQLDataSource.getRowCount(rs);
            LOGGER.debug("Loading Guild Data from Database...");
            while (rs.next()) {
                GuildData guildData = new GuildData(rs.getString("guild_id"));
                String guild_id = rs.getString("guild_id");
                guildData.setEntryLogChannel(rs.getString("logCh_id"));
                guildData.setMessageDeleteLogChannel(rs.getString("msg_delete"));
                guildData.setMessageUpdateLogChannel(rs.getString("msg_update"));
                if (rs.getBoolean("collect_message")) {
                    guildData.setAllowCollectMessage();
                } else {
                    guildData.setDenyCollectMessage();
                }
                guildManager.addGuild(guild_id, guildData);
            }
            while (gRs.next()) {
                GuildData data = GuildDataManager.getData().fromGuild(gRs.getString("id"));
                data.setMemberCount(gRs.getInt("member_count"));
                data.setFun_count(gRs.getInt("fun_count"));
            }
            while (countCh.next()) {
                GuildData data = GuildDataManager.getData().fromGuild(countCh.getString("id"));
                data.setCountChannel(countCh.getString("channel_id"));
                data.setCountChannelTitle(countCh.getString("channel_title"));
                data.setMemberCountActivate(countCh.getBoolean("activation"));
            }
            LOGGER.debug("Found " + count + " Guild Objects and All Loaded!");
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static Member getMember(String messageId, Guild guild) {
        Member member = null;
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement("SELECT author FROM message WHERE id = '" + messageId + "';")
        ) {
            ResultSet rs = statement.executeQuery();
            rs.next();
            member = guild.getMemberById(rs.getString("author"));
            rs.close();

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return member;
    }

    public static void cacheGuild(Guild guild) {
        Guild g = Main.bot.getGuildById(guild.getId());
        User gOwner = Main.bot.retrieveUserById(g.getOwnerId()).complete();
        String gName = guild.getName().replace("'", "\\'").replace("\"", "\\\"");
        String gOName = gOwner.getName().replace("'", "\\'").replace("\"", "\\\"");
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement st1 = connection.prepareStatement("INSERT INTO guilds VALUES ('" + guild.getId() + "','" + gName + "','" + gOwner.getId() + "','" + gOName + "', " + guild.getMemberCount() + ")");
                PreparedStatement st2 = connection.prepareStatement("INSERT INTO guild_config VALUE ('" + guild.getId() + "', null, null, null, null, null, null,false);")
        ) {
            st1.executeUpdate();
            st2.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static List<Guild> getGuilds() {
        List<Guild> list = new ArrayList<>();
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("SELECT * FROM guilds;")
        ) {
            ResultSet rs = statement.executeQuery();
            while (rs.next()) {
                list.add(Main.bot.getGuildById(rs.getString("id")));
            }
            rs.close();

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    public static void deleteGuild(Guild guild) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement st1 = connection.prepareStatement("DELETE FROM guilds WHERE id = '" + guild.getId() + "';");
                PreparedStatement st2 = connection.prepareStatement("DELETE FROM guild_config WHERE guild_id = '" + guild.getId() + "';")
        ) {
            st1.executeUpdate();
            st2.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
