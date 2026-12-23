package me.mchdf.mcbot.task;

import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.database.query.Ticket;
import me.mchdf.mcbot.ticket.TicketThreads;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 열려 있는 티켓의 기록용 스레드가 오래 조용해서 보관되면 다시 연다. 봇이 켜진 직후와 그 뒤로 하루마다 확인한다. */
public class TicketThreadLife {

    private static final Logger LOGGER = LoggerFactory.getLogger(TicketThreadLife.class);
    /** Ready 이벤트는 다시 연결될 때도 올 수 있으므로 한 번만 예약한다. */
    private static final AtomicBoolean STARTED = new AtomicBoolean();

    public void run() {
        if (!STARTED.compareAndSet(false, true)) {
            return;
        }
        Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "ticket-thread-life");
            thread.setDaemon(true);
            return thread;
        }).scheduleAtFixedRate(TicketThreadLife::reopenAll, 1, TimeUnit.DAYS.toMinutes(1), TimeUnit.MINUTES);
    }

    private static void reopenAll() {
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
        String threadId = Ticket.getThreadIdByChannelId(channelId);
        if (channel == null || threadId == null) {
            return;
        }
        if (TicketThreads.open(channel.getGuild(), threadId) == null) {
            LOGGER.warn("티켓 기록 스레드가 없음: channel={}, thread={}", channelId, threadId);
        }
    }
}
