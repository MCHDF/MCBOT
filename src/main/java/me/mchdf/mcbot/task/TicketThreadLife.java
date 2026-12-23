package me.mchdf.mcbot.task;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.database.query.Ticket;
import me.mchdf.mcbot.ticket.OpenTicket;
import me.mchdf.mcbot.ticket.TicketThreads;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 예전 버전이 만든 티켓의 빈 정보를 채우고, 열려 있는 티켓의 기록용 스레드가 오래 조용해서 보관되면 다시 연다. 봇이 켜진 직후와 그 뒤로 하루마다 확인한다. */
public class TicketThreadLife {

    private static final Logger LOGGER = LoggerFactory.getLogger(TicketThreadLife.class);
    /** Ready 이벤트는 다시 연결될 때도 올 수 있으므로 한 번만 예약한다. */
    private static final AtomicBoolean STARTED = new AtomicBoolean();

    public void run() {
        if (!STARTED.compareAndSet(false, true)) {
            return;
        }
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "ticket-thread-life");
            thread.setDaemon(true);
            return thread;
        });
        executor.execute(TicketThreadLife::fillMissingGuilds);
        executor.scheduleAtFixedRate(TicketThreadLife::reopenAll, 1, TimeUnit.DAYS.toMinutes(1), TimeUnit.MINUTES);
    }

    private static void fillMissingGuilds() {
        try {
            Ticket.fillMissingGuilds(Main.bot);
        } catch (Exception e) {
            LOGGER.error("예전 티켓의 길드를 채우지 못함", e);
        }
    }

    private static void reopenAll() {
        // 시작할 때 채우지 못한 티켓이 있으면 다시 시도한다. 기록 채널을 알아야 보관된 스레드를 찾을 수 있다.
        fillMissingGuilds();
        // 예외가 밖으로 나가면 다음 실행이 취소된다.
        try {
            for (String channelId : Ticket.getOpenChannelIds()) {
                TicketThreads.submit("티켓 스레드 유지 (channel " + channelId + ")", () -> reopen(channelId));
            }
        } catch (Exception e) {
            LOGGER.error("티켓 스레드 유지 작업 실패", e);
        }
    }

    private static void reopen(String channelId) {
        TextChannel channel = Main.bot.getTextChannelById(channelId);
        // 차례를 기다리는 동안 티켓이 닫혔을 수 있으므로 지금 기록을 다시 읽는다.
        OpenTicket ticket = Ticket.find(channelId);
        if (channel == null || ticket == null || !ticket.isLogged()) {
            return;
        }
        if (TicketThreads.open(channel.getGuild(), ticket) == null) {
            LOGGER.warn("티켓 기록 스레드가 없음: channel={}, thread={}", channelId, ticket.threadId());
        }
    }
}
