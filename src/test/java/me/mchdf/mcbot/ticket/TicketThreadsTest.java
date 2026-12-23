package me.mchdf.mcbot.ticket;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.SelfMember;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.managers.channel.concrete.ThreadChannelManager;
import net.dv8tion.jda.api.requests.restaction.pagination.ThreadChannelPaginationAction;
import net.dv8tion.jda.api.utils.Procedure;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TicketThreadsTest {

    private static final long LOG_CHANNEL = 5;
    private static final OpenTicket TICKET = new OpenTicket("10", LOG_CHANNEL, null);

    /** 봇이 기록 채널에서 스레드 관리 권한을 갖고 있는지 */
    private boolean canManageThreads = true;
    /** 스레드에 실제로 보낸 변경 요청 */
    private final List<String> changes = new ArrayList<>();

    @Test
    void activeThreadIsReturnedUntouched() {
        ThreadChannel thread = thread("10", false, false);
        assertSame(thread, TicketThreads.open(guild(thread, List.of(), List.of()), TICKET));
        assertEquals(List.of(), changes);
    }

    @Test
    void archivedThreadMissingFromCacheIsFoundAmongPublicThreads() {
        ThreadChannel thread = thread("10", true, false);
        Guild guild = guild(null, List.of(thread("9", true, false), thread), List.of());
        assertSame(thread, TicketThreads.open(guild, TICKET));
        assertEquals(List.of("setArchived=false", "complete"), changes);
    }

    @Test
    void archivedPrivateThreadIsFoundToo() {
        ThreadChannel thread = thread("10", true, false);
        assertSame(thread, TicketThreads.open(guild(null, List.of(), List.of(thread)), TICKET));
    }

    @Test
    void privateThreadsAreSkippedWithoutPermission() {
        canManageThreads = false;
        assertNull(TicketThreads.open(guild(null, List.of(), null), TICKET));
    }

    @Test
    void ticketWithoutLogHasNoThread() {
        Guild untouched = stub(Guild.class, (method, args) -> {
            throw new UnsupportedOperationException(method);
        });
        assertNull(TicketThreads.open(untouched, new OpenTicket("", null, 1L)));
    }

    @Test
    void archivedThreadIsSearchedInTheChannelStoredWithTheTicket() {
        Guild guild = guild(null, List.of(thread("10", true, false)), List.of());
        assertNull(TicketThreads.open(guild, new OpenTicket("10", LOG_CHANNEL + 1, null)));
        assertNull(TicketThreads.open(guild, new OpenTicket("10", null, null)));
    }

    @Test
    void lockedThreadIsUnlocked() {
        ThreadChannel thread = thread("10", true, true);
        TicketThreads.open(guild(thread, List.of(), List.of()), TICKET);
        assertEquals(List.of("setArchived=false", "setLocked=false", "complete"), changes);
    }

    @Test
    void deletedThreadIsNull() {
        assertNull(TicketThreads.open(guild(null, List.of(thread("9", true, false)), List.of()), TICKET));
    }

    @Test
    void lookupFailureIsNotMistakenForDeletedThread() {
        assertThrows(IllegalStateException.class, () -> TicketThreads.open(guild(null, null, List.of()), TICKET));
    }

    private Guild guild(ThreadChannel cached, List<ThreadChannel> publicArchived, List<ThreadChannel> privateArchived) {
        TextChannel parent = stub(TextChannel.class, (method, args) -> switch (method) {
            case "retrieveArchivedPublicThreadChannels" -> pages(publicArchived);
            case "retrieveArchivedPrivateThreadChannels" -> pages(privateArchived);
            default -> throw new UnsupportedOperationException(method);
        });
        SelfMember self = stub(SelfMember.class, (method, args) -> switch (method) {
            case "hasPermission" -> canManageThreads;
            default -> throw new UnsupportedOperationException(method);
        });
        return stub(Guild.class, (method, args) -> switch (method) {
            case "getThreadChannelById" -> cached;
            case "getTextChannelById" -> args[0].equals(LOG_CHANNEL) ? parent : null;
            case "getSelfMember" -> self;
            default -> throw new UnsupportedOperationException(method);
        });
    }

    /** @param threads null이면 목록 요청이 실패한다 */
    @SuppressWarnings("unchecked")
    private static ThreadChannelPaginationAction pages(List<ThreadChannel> threads) {
        return stub(ThreadChannelPaginationAction.class, (method, args) -> {
            if (!method.equals("forEachAsync")) {
                throw new UnsupportedOperationException(method);
            }
            if (threads == null) {
                return CompletableFuture.failedFuture(new RuntimeException("요청 실패"));
            }
            for (ThreadChannel thread : threads) {
                if (!((Procedure<ThreadChannel>) args[0]).execute(thread)) {
                    break;
                }
            }
            return CompletableFuture.completedFuture(null);
        });
    }

    private ThreadChannel thread(String id, boolean archived, boolean locked) {
        ThreadChannelManager[] manager = new ThreadChannelManager[1];
        manager[0] = stub(ThreadChannelManager.class, (method, args) -> switch (method) {
            case "setArchived", "setLocked" -> {
                changes.add(method + "=" + args[0]);
                yield manager[0];
            }
            case "timeout" -> manager[0];
            case "complete" -> {
                changes.add(method);
                yield null;
            }
            default -> throw new UnsupportedOperationException(method);
        });
        return stub(ThreadChannel.class, (method, args) -> switch (method) {
            case "getId" -> id;
            case "isArchived" -> archived;
            case "isLocked" -> locked;
            case "getManager" -> manager[0];
            case "toString" -> "thread " + id;
            default -> throw new UnsupportedOperationException(method);
        });
    }

    private interface Handler {
        Object call(String method, Object[] args);
    }

    private static <T> T stub(Class<T> type, Handler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, args) -> handler.call(method.getName(), args)));
    }
}
