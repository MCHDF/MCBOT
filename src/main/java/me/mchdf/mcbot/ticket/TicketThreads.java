package me.mchdf.mcbot.ticket;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.managers.channel.concrete.ThreadChannelManager;
import net.dv8tion.jda.api.requests.restaction.pagination.ThreadChannelPaginationAction;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 티켓 대화를 옮겨 적는 기록용 스레드를 다룬다.
 * <p>
 * Discord 요청을 기다리는 작업이라 이벤트 스레드 밖에서 돌리고, 스레드를 하나만 써서 들어온 순서대로 처리한다.
 * 그래서 메시지는 올라온 순서대로 옮겨지고, 티켓을 닫는 작업은 그 전에 올라온 메시지가 모두 옮겨진 뒤에 실행된다.
 */
public final class TicketThreads {

    private static final Logger LOGGER = LoggerFactory.getLogger(TicketThreads.class);

    /** 요청 하나가 전송되기를 기다리는 최대 시간. 한 요청이 밀리면 뒤의 작업도 모두 기다리므로 제한을 둔다. */
    static final long REQUEST_TIMEOUT_SECONDS = 30;
    /** 보관된 스레드 목록을 끝까지 뒤지는 데 쓰는 최대 시간 */
    private static final long LOOKUP_TIMEOUT_SECONDS = 60;

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "ticket-thread");
        thread.setDaemon(true);
        return thread;
    });

    private TicketThreads() {
    }

    /** 작업을 줄 세운다. 작업이 실패해도 로그만 남기고 다음 작업으로 넘어간다. */
    public static void submit(@NotNull String description, @NotNull Runnable task) {
        WORKER.execute(() -> {
            try {
                task.run();
            } catch (Exception e) {
                LOGGER.error("{} 실패", description, e);
            }
        });
    }

    /**
     * 티켓의 기록용 스레드를 찾아 쓸 수 있는 상태로 돌려준다. 보관되었거나 잠겨 있으면 푼다.
     * JDA는 보관된 스레드를 캐시에서 빼므로, 캐시에 없으면 보관 목록에서 찾는다.
     * 응답을 기다리므로 {@link #submit} 안에서만 호출한다.
     *
     * @return 스레드가 삭제되었거나 기록하지 않는 티켓이면 null
     */
    public static @Nullable ThreadChannel open(@NotNull Guild guild, @NotNull OpenTicket ticket) {
        if (!ticket.isLogged()) {
            return null;
        }
        ThreadChannel thread = guild.getThreadChannelById(ticket.threadId());
        if (thread == null) {
            thread = findArchived(guild, ticket);
        }
        if (thread == null) {
            return null;
        }
        if (thread.isArchived() || thread.isLocked()) {
            ThreadChannelManager manager = thread.getManager().setArchived(false);
            if (thread.isLocked()) {
                manager = manager.setLocked(false);
            }
            manager.timeout(REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS).complete();
        }
        return thread;
    }

    /** 스레드에 글을 보낸다. 유저가 쓴 글을 옮기므로 멘션(@everyone 등)은 울리지 않게 한다. */
    static @NotNull Message send(@NotNull ThreadChannel thread, @NotNull String text) {
        return thread.sendMessage(text)
                .setAllowedMentions(List.of())
                .timeout(REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .complete();
    }

    private static @Nullable ThreadChannel findArchived(Guild guild, OpenTicket ticket) {
        String threadId = ticket.threadId();
        TextChannel parent = ticket.logChannelId() == null ? null : guild.getTextChannelById(ticket.logChannelId());
        if (parent == null) {
            LOGGER.warn("티켓 기록 채널({})이 없어 보관된 스레드를 찾을 수 없음", ticket.logChannelId());
            return null;
        }
        // 스레드는 공개로 만든다. 비공개 목록은 예전에 비공개로 만들어진 스레드가 있을 때를 위한 것으로, 스레드 관리 권한이 있어야 볼 수 있다.
        ThreadChannel found = find(parent.retrieveArchivedPublicThreadChannels(), threadId);
        if (found != null || !guild.getSelfMember().hasPermission(parent, Permission.MANAGE_THREADS)) {
            return found;
        }
        return find(parent.retrieveArchivedPrivateThreadChannels(), threadId);
    }

    private static @Nullable ThreadChannel find(ThreadChannelPaginationAction archived, String threadId) {
        AtomicReference<ThreadChannel> found = new AtomicReference<>();
        try {
            archived.forEachAsync(thread -> {
                if (thread.getId().equals(threadId)) {
                    found.set(thread);
                    return false;
                }
                return true;
            }).get(LOOKUP_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("보관된 스레드를 찾는 중 중단됨 (" + threadId + ")", e);
        } catch (Exception e) {
            throw new IllegalStateException("보관된 스레드 목록을 읽지 못함 (" + threadId + ")", e);
        }
        return found.get();
    }
}
