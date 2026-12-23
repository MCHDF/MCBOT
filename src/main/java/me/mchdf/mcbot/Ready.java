package me.mchdf.mcbot;

import me.mchdf.mcbot.database.PiSQL;
import me.mchdf.mcbot.database.query.Messages;

import me.mchdf.mcbot.task.PurgeDeletedUsers;
import me.mchdf.mcbot.task.SaveUserData;
import me.mchdf.mcbot.task.TicketThreadLife;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import me.mchdf.mcbot.task.SaveGuildData;
import me.mchdf.mcbot.utils.Initializer;
import net.dv8tion.jda.api.OnlineStatus;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.events.session.ReadyEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.util.concurrent.atomic.AtomicBoolean;

import me.mchdf.mcbot.dashboard.DashboardApi;
import me.mchdf.mcbot.dashboard.DashboardService;
import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.JDA;

public class Ready extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(Ready.class);
    private static final AtomicBoolean DASHBOARD_API_STARTED = new AtomicBoolean();

    @Override
    public void onReady(@NotNull ReadyEvent event) {
        LOGGER.info(event.getJDA().getSelfUser().getGlobalName() + " 준비 완료");
        PiSQL.loadData();
        // 이전 데이터의 messages.guild_id 채우기 (봇이 볼 수 있는 채널만)
        Messages.backfillGuildIds(event.getJDA());
        Initializer.on();
        GuildDataManager.getData().getGuildList().forEach(id -> {
            GuildData guildData = GuildDataManager.getData().fromGuild(id);
            Guild guild = event.getJDA().getGuildById(id);
            if (guildData != null && guild != null) {
                try {
                    guildData.updateCountChannelName(guild.getMemberCount());
                } catch (RuntimeException e) {
                    // 한 길드 때문에 아래의 주기 저장이 시작되지 않으면 안 된다.
                    LOGGER.error("카운트 채널 이름을 바꾸지 못함 (guild {})", id, e);
                }
            }
        });

        SaveGuildData saveGuildData = new SaveGuildData();
        SaveUserData saveUserData = new SaveUserData();
        TicketThreadLife threadLife = new TicketThreadLife();

        saveUserData.run();
        saveGuildData.run();
        threadLife.run();
        new PurgeDeletedUsers().run(event.getJDA());
        startDashboardApi(event.getJDA());
        
        event.getJDA().getPresence().setStatus(OnlineStatus.ONLINE);
    }

    /** 관리 홈페이지용 내부 API. .env에 포트와 토큰이 모두 있을 때만 켠다. */
    private static void startDashboardApi(JDA jda) {
        String port = Config.DASHBOARD_API_PORT;
        String token = Config.DASHBOARD_API_TOKEN;
        if (port == null || port.isBlank() || token == null || token.isBlank()) {
            LOGGER.info("대시보드 API 꺼짐 (DASHBOARD_API_PORT, DASHBOARD_API_TOKEN 미설정)");
            return;
        }
        if (!DASHBOARD_API_STARTED.compareAndSet(false, true)) {
            return;
        }
        try {
            DashboardApi api = DashboardApi.start(Config.DASHBOARD_API_HOST, Integer.parseInt(port.strip()), token.strip(),
                    new DashboardService(jda));
            LOGGER.info("대시보드 API 시작 ({}:{})", Config.DASHBOARD_API_HOST, api.port());
        } catch (Exception e) {
            // API가 안 떠도 봇은 계속 동작
            DASHBOARD_API_STARTED.set(false);
            LOGGER.error("대시보드 API를 시작하지 못함", e);
        }
    }
}
