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
import java.util.List;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

public class SaveGuildData {

    private static final Logger LOGGER = LoggerFactory.getLogger(SaveGuildData.class);

    private static final AtomicBoolean SHUTDOWN_HOOK_REGISTERED = new AtomicBoolean();

    public void run() {

        Timer timer = new Timer(true);
        TimerTask timerTask = new TimerTask() {
            public void run() {
                try {
                    GuildDataManager guildManager = GuildDataManager.getData();
                    forEachGuild(guildManager.getGuildList(), id -> {
                        GuildData data = guildManager.fromGuild(id);
                        // 목록을 읽은 뒤에 봇이 나간 길드
                        if (data == null) {
                            return;
                        }
                        saveConfigPerGuild(data);
                        saveCountConfig(data);
                        // 봇이 꺼진 사이에 나갔거나 Discord 장애로 잠시 사라진 길드는 이름 · 소유자 · 멤버 수를 알 수 없다.
                        Guild guild = guildManager.getGuild(id);
                        if (guild != null) {
                            saveGuildData(guild);
                        }
                    });
                    LOGGER.debug("Guild Config Data Backup has done.");
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        };
        timer.schedule(timerTask, 1000L, 30000L);

        // 주기 저장 사이에 바뀐 설정과 카운터가 종료 때 사라지지 않도록, 프로세스가 끝날 때 한 번 더 저장한다.
        // (Ctrl+C나 kill 같은 정상 종료에서만 실행된다. kill -9나 전원 차단에서는 실행되지 않는다.)
        if (SHUTDOWN_HOOK_REGISTERED.compareAndSet(false, true)) {
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                int saved = saveOnShutdown();
                System.out.println("종료 전 길드 데이터 저장: " + saved + "개");
            }, "save-guild-data-on-shutdown"));
        }
    }

    /** 한 길드에서 실패해도 나머지 길드는 계속 저장한다. */
    static void forEachGuild(List<String> guildIds, Consumer<String> save) {
        for (String id : guildIds) {
            try {
                save.accept(id);
            } catch (RuntimeException e) {
                LOGGER.error("길드 데이터 저장 실패 (guild {})", id, e);
            }
        }
    }

    /**
     * 종료 직전에 메모리에만 있는 길드 값(메시지 수집 여부, 카운터, 멤버 수 채널 설정)을 저장한다.
     * 종료 중에는 JDA도 함께 내려가므로 Discord에 물어봐야 하는 값(길드 이름, 소유자, 멤버 수)은 건드리지 않는다.
     * 연결을 한 번만 얻어서 쓰므로, DB가 응답하지 않아도 연결 대기(최대 30초)는 한 번으로 끝난다.
     *
     * @return 실제로 저장한 길드 수
     */
    public int saveOnShutdown() {
        int count = 0;
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement guild_config = connection.prepareStatement("UPDATE guild_config SET collect_message=? WHERE guild_id=?");
                PreparedStatement guild_data = connection.prepareStatement("UPDATE guilds SET fun_count=? WHERE id=?");
                PreparedStatement guild_count = connection.prepareStatement("UPDATE guild_count_member SET " +
                        "channel_id=?, " +
                        "channel_title=?, " +
                        "activation=? " +
                        "WHERE id=?")
        ) {
            GuildDataManager guildManager = GuildDataManager.getData();
            for (String id : guildManager.getGuildList()) {
                GuildData data = guildManager.fromGuild(id);
                if (data == null) {
                    continue;
                }
                try {
                    guild_config.setBoolean(1, data.isAllowedCollectMessage());
                    guild_config.setString(2, id);
                    guild_config.executeUpdate();

                    guild_data.setInt(1, data.getFun_count());
                    guild_data.setString(2, id);
                    guild_data.executeUpdate();

                    guild_count.setString(1, data.getCountChannelID());
                    guild_count.setString(2, data.getCountChannelTitle());
                    guild_count.setBoolean(3, data.isMemberCountActivate());
                    guild_count.setString(4, id);
                    guild_count.executeUpdate();
                    count++;
                } catch (SQLException e) {
                    e.printStackTrace();
                    // 한 길드의 값 문제라면 나머지는 계속 저장하고, 연결 자체가 끊겼다면 멈춘다.
                    if (!connection.isValid(2)) {
                        break;
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return count;
    }

    public void saveConfigPerGuild(GuildData data) {
        try (
                Connection connection = SQLDataSource.getConnection();
                // 로그 채널은 guild_log_channels에 즉시 저장되므로 여기서 다루지 않음
                PreparedStatement guild_config = connection.prepareStatement("UPDATE guild_config SET collect_message=? WHERE guild_id=?")
        ) {
            guild_config.setBoolean(1, data.isAllowedCollectMessage());
            guild_config.setString(2, data.getID());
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

