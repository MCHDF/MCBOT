package me.mchdf.mcbot.ticket;

import java.util.List;
import java.util.concurrent.TimeUnit;

import me.mchdf.mcbot.database.query.Ticket;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.events.message.MessageUpdateEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.jetbrains.annotations.NotNull;

/** 티켓 채널에서 수정된 메시지를 기록용 스레드에도 반영한다. */
public class TicketMessageUpdate extends ListenerAdapter {

    @Override
    public void onMessageUpdate(@NotNull MessageUpdateEvent event) {
        if (event.getAuthor().isBot() || event.getMessage().isWebhookMessage() || !event.isFromType(ChannelType.TEXT)) {
            return;
        }
        String channelId = event.getChannel().getId();
        OpenTicket ticket = Ticket.find(channelId);
        if (ticket == null || !ticket.isLogged()) {
            return;
        }
        List<String> parts = TicketTranscript.render(event.getMessage(), event.getMember());
        TicketThreads.submit("티켓 메시지 수정 반영 (channel " + channelId + ", message " + event.getMessageId() + ")",
                () -> update(event.getMessage(), channelId, parts));
    }

    private static void update(Message message, String channelId, List<String> parts) {
        OpenTicket ticket = Ticket.find(channelId);
        List<String> copies = Ticket.getThreadMessageIds(message.getId());
        // 티켓이 닫혔거나 옮긴 적 없는 메시지면 고칠 것이 없다.
        if (ticket == null || copies.isEmpty()) {
            return;
        }
        ThreadChannel thread = TicketThreads.open(message.getGuild(), ticket);
        if (thread == null) {
            return;
        }
        // 글이 길어지거나 짧아지면 나뉜 개수가 달라지므로, 모자라면 더 보내고 남으면 지운다.
        for (int i = 0; i < parts.size(); i++) {
            if (i < copies.size()) {
                thread.editMessageById(copies.get(i), parts.get(i))
                        .setAllowedMentions(List.of())
                        .timeout(TicketThreads.REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS).complete();
            } else {
                Message added = TicketThreads.send(thread, parts.get(i));
                Ticket.cacheTicketMessage(channelId, ticket.threadId(), message.getId(), added.getId());
            }
        }
        for (int i = parts.size(); i < copies.size(); i++) {
            thread.deleteMessageById(copies.get(i))
                    .timeout(TicketThreads.REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS).complete();
            Ticket.deleteThreadMessage(copies.get(i));
        }
    }
}
