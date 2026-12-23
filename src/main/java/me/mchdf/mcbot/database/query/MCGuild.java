package me.mchdf.mcbot.database.query;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MCGuild {

    private static final Logger LOGGER = LoggerFactory.getLogger(MCGuild.class);
    private static final String INFO_OTHERS_COLUMN = "info_others";
    private static final String COUNT_TITLE_COLUMN = "count_title";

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
            boolean hasInfoOthers = hasColumn(rs, INFO_OTHERS_COLUMN);
            if (!hasInfoOthers) {
                LOGGER.warn("guild_config.{} 컬럼이 없음 (009 마이그레이션 미적용). /info 타인 조회는 모든 길드에서 허용으로 동작함", INFO_OTHERS_COLUMN);
            }
            boolean hasCountTitle = hasColumn(rs, COUNT_TITLE_COLUMN);
            if (!hasCountTitle) {
                LOGGER.warn("guild_config.{} 컬럼이 없음 (010 마이그레이션 미적용). 카운트 채널을 껐을 때의 제목은 재시작하면 잊어버림", COUNT_TITLE_COLUMN);
            }
            while (rs.next()) {
                GuildData guildData = new GuildData(rs.getString("guild_id"));
                String guild_id = rs.getString("guild_id");
                if (rs.getBoolean("collect_message")) {
                    guildData.setAllowCollectMessage();
                } else {
                    guildData.setDenyCollectMessage();
                }
                if (hasInfoOthers) {
                    guildData.setInfoOthersAllowed(rs.getBoolean(INFO_OTHERS_COLUMN));
                }
                if (hasCountTitle) {
                    guildData.setLastCountChannelTitle(rs.getString(COUNT_TITLE_COLUMN));
                }
                guildManager.addGuild(guild_id, guildData);
            }
            while (gRs.next()) {
                GuildData data = guildManager.fromGuild(gRs.getString("id"));
                if (data == null) {
                    LOGGER.warn("guilds에만 있고 guild_config에는 없는 길드 (guild {})", gRs.getString("id"));
                    continue;
                }
                data.setMemberCount(gRs.getInt("member_count"));
                data.setFun_count(gRs.getInt("fun_count"));
            }
            while (countCh.next()) {
                if (!applyCountChannel(guildManager.fromGuild(countCh.getString("id")), countCh.getString("channel_id"),
                        countCh.getString("channel_title"), countCh.getBoolean("activation"))) {
                    LOGGER.warn("봇이 나간 길드의 카운트 채널 설정이 남아 있어 건너뜀 (guild {})", countCh.getString("id"));
                }
            }
            LogConfigs.loadAll().forEach((guildId, config) -> {
                GuildData data = guildManager.fromGuild(guildId);
                if (data == null) {
                    LOGGER.warn("로그 설정이 있지만 길드 데이터가 없음 (guild {})", guildId);
                    return;
                }
                data.setLogConfig(config);
            });
            LOGGER.debug("Found " + count + " Guild Objects and All Loaded!");
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private static boolean hasColumn(ResultSet rs, String column) throws SQLException {
        ResultSetMetaData meta = rs.getMetaData();
        for (int i = 1; i <= meta.getColumnCount(); i++) {
            if (meta.getColumnLabel(i).equalsIgnoreCase(column)) {
                return true;
            }
        }
        return false;
    }

    /**
     * /info 타인 조회 허용 여부를 저장.
     *
     * @return 저장에 성공했으면 true (실패하면 메모리의 설정을 바꾸지 말 것)
     */
    public static boolean saveInfoOthersAllowed(String guildId, boolean allowed) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "UPDATE guild_config SET " + INFO_OTHERS_COLUMN + " = ? WHERE guild_id = ?")
        ) {
            statement.setBoolean(1, allowed);
            statement.setString(2, guildId);
            return statement.executeUpdate() == 1;
        } catch (SQLException e) {
            LOGGER.error("/info 타인 조회 설정 저장 실패 (guild {})", guildId, e);
            return false;
        }
    }

    /**
     * 카운트 채널을 끄기 전에 쓰던 제목을 저장. 다시 켤 때 대시보드가 이 제목을 채워 줌.
     *
     * @return 저장에 성공했으면 true (실패해도 메모리에는 남으므로 재시작 전까지는 기억함)
     */
    public static boolean saveLastCountChannelTitle(String guildId, String title) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "UPDATE guild_config SET " + COUNT_TITLE_COLUMN + " = ? WHERE guild_id = ?")
        ) {
            statement.setString(1, title);
            statement.setString(2, guildId);
            return statement.executeUpdate() == 1;
        } catch (SQLException e) {
            LOGGER.warn("카운트 채널 제목 기억 실패 (guild {}). 010 마이그레이션을 적용했는지 확인할 것", guildId, e);
            return false;
        }
    }

    public static Member getMember(String messageId, Guild guild) {
        Member member = null;
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement("SELECT author FROM message WHERE id = ?;")
        ) {
            statement.setString(1, messageId);
            ResultSet rs = statement.executeQuery();
            rs.next();
            member = guild.getMemberById(rs.getString("author"));
            rs.close();

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return member;
    }

    /**
     * @param data 봇이 이미 나간 길드의 설정이면 null. 여기서 멈추면 그 뒤의 시작 과정(로그 설정, 유저 데이터, 주기 저장, 대시보드)이
     *             모든 길드에서 실행되지 않으므로 건너뛴다.
     * @return 반영했는지
     */
    static boolean applyCountChannel(@Nullable GuildData data, @Nullable String channelId, @Nullable String title, boolean activation) {
        if (data == null) {
            return false;
        }
        data.setCountChannel(channelId);
        data.setCountChannelTitle(title);
        data.setMemberCountActivate(activation);
        return true;
    }

    public static void cacheGuild(Guild guild) {
        // 봇이 꺼진 사이에 나갔던 길드는 예전 설정이 남아 있고, 남아 있으면 카운트 채널을 다시 켤 때 행이 중복돼 저장에 실패한다.
        deleteCountChannel(guild);
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement st1 = connection.prepareStatement("INSERT INTO guilds VALUES (?,?,?,?,0,0)");
                PreparedStatement st2 = connection.prepareStatement("INSERT INTO guild_config (guild_id) VALUES (?)")
        ) {
            st1.setString(1, guild.getId());
            st1.setString(2, guild.getName());
            st1.setString(3, guild.getOwnerId());
            st1.setString(4, guild.getOwner().getEffectiveName());

            st2.setString(1, guild.getId());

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
                PreparedStatement st1 = connection.prepareStatement("DELETE FROM guilds WHERE id = ?;");
                PreparedStatement st2 = connection.prepareStatement("DELETE FROM guild_config WHERE guild_id = ?;")
        ) {
            st1.setString(1, guild.getId());
            st2.setString(1, guild.getId());
            st1.executeUpdate();
            st2.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
        deleteCountChannel(guild);
        LogConfigs.removeGuild(guild.getIdLong());
        DashboardGrants.removeGuild(guild.getIdLong());
        TicketConfigs.removeGuild(guild.getIdLong());
    }

    private static void deleteCountChannel(Guild guild) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("DELETE FROM guild_count_member WHERE id = ?;")
        ) {
            statement.setString(1, guild.getId());
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("카운트 채널 설정을 지우지 못함 (guild {})", guild.getId(), e);
        }
    }
}
