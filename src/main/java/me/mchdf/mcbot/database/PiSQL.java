package me.mchdf.mcbot.database;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildManager;
import me.mchdf.mcbot.user.UserData;
import me.mchdf.mcbot.user.UserDataManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.utils.Config;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class PiSQL {

    private static final Logger LOGGER = LoggerFactory.getLogger(PiSQL.class);
    static String host = Config.DB_HOST;
    static String user = Config.DB_USER;
    static String pass = Config.DB_PASS;
    static String schema = Config.DB_SCHEMA;

    public static void connect() {
        if (host == null || schema == null || user == null || pass == null) {
            LOGGER.warn("데이터베이스 접속에 필요한 정보가 누락되었습니다. .env 파일을 다시 한번 확인하여 주세요.");
            Main.bot.shutdownNow();
        } else {
            long start = System.currentTimeMillis();
            LOGGER.info("Connect Database...");
            LOGGER.info("Hikari CP Register...");
            String jdbc = "jdbc:mariadb://" + host + "/" + schema + "?allowPublicKeyRetrieval=true&useSSL=false";
            SQLDataSource.setConfig(new HikariConfigBuilder()
                    .setJdbcUrl(jdbc)
                    .setUsername(user)
                    .setPassword(pass)
            );

            long end = System.currentTimeMillis();
            LOGGER.info("Done! ({}ms)", (end - start));
        }
    }

    public static void loadGuilds() {
        GuildManager guildManager = GuildManager.getData();
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement("SELECT * FROM guild_config;", ResultSet.TYPE_SCROLL_INSENSITIVE, ResultSet.CONCUR_UPDATABLE);
            PreparedStatement countChState = connection.prepareStatement("SELECT * FROM guild_count_member");
            PreparedStatement guilds = connection.prepareStatement("SELECT * FROM guilds;");
        ) {
            ResultSet gRs = guilds.executeQuery();
            ResultSet rs = statement.executeQuery();
            ResultSet countCh = countChState.executeQuery();
            int count = SQLDataSource.getRowCount(rs);
            LOGGER.debug("Loading Guild Data from Database...");
            while (rs.next()) {
                GuildData guildData = new GuildData(rs.getString("guild_id"));
                String guild_id = rs.getString("guild_id");
                guildData.setLogChannel(rs.getString("logCh_id"));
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
                GuildData data = GuildManager.getData().getGuildData(gRs.getString("id"));
                data.setMemberCount(gRs.getInt("member_count"));
            }
            while (countCh.next()) {
                GuildData data = GuildManager.getData().getGuildData(countCh.getString("id"));
                data.setCountChannel(countCh.getString("channel_id"));
                data.setCountChannelTitle(countCh.getString("channel_title"));
                data.setMemberCountActivate(countCh.getBoolean("activation"));
            }
            LOGGER.debug("Found " + count + " Guild Objects and All Loaded!");
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // WIP
    public static void loadUsers() {
        // user_tos
        UserDataManager userDataManager = UserDataManager.getData();
        String query = "SELECT users.id, name, level, xp, money, daily_next, allow_xp, allow_economy FROM users JOIN user_config on users.id = user_config.id;";
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement(query, ResultSet.TYPE_SCROLL_INSENSITIVE, ResultSet.CONCUR_UPDATABLE);
        ) {
            ResultSet rs = statement.executeQuery();
            int count = SQLDataSource.getRowCount(rs);
            LOGGER.debug("Loading User Data from Database...");
            while (rs.next()) {
                UserData data = new UserData(rs.getString("id"));
                data.setName(rs.getString("name"));
                data.setLevel(rs.getInt("level"));
                data.setXP(rs.getInt("xp"));
                data.setMoney(rs.getInt("money"));
                data.setNextDaily(rs.getString("daily_next"));
                if (rs.getBoolean("allow_xp")) {
                    data.setAllowXP();
                } else {
                    data.setDenyXP();
                }
                if (rs.getBoolean("allow_economy")) {
                    data.setAllowEconomy();
                } else {
                    data.setDenyEconomy();
                }
                userDataManager.addUser(rs.getString("id"), data);
            }
            LOGGER.debug("Found " + count + " User Objects and All Loaded!");
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
