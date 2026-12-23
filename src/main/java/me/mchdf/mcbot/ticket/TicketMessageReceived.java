package me.mchdf.mcbot.ticket;

import java.io.InputStream;
import java.util.List;
import java.util.concurrent.TimeUnit;

import me.mchdf.mcbot.database.query.Ticket;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.utils.FileUpload;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 티켓 채널의 메시지와 첨부파일을 기록용 스레드로 옮긴다. */
public class TicketMessageReceived extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(TicketMessageReceived.class);
    private static final long DOWNLOAD_TIMEOUT_SECONDS = 60;

    @Override
    public void onMessageReceived(@NotNull MessageReceivedEvent event) {
        if (event.getAuthor().isBot() || event.isWebhookMessage() || !event.isFromGuild() || event.getChannelType() != ChannelType.TEXT) {
            return;
        }
        String channelId = event.getChannel().getId();
        OpenTicket ticket = Ticket.find(channelId);
        if (ticket == null || !ticket.isLogged()) {
            return;
        }
        List<String> parts = TicketTranscript.render(event.getMessage(), event.getMember());
        TicketThreads.submit("티켓 메시지 옮기기 (channel " + channelId + ", message " + event.getMessageId() + ")",
                () -> copy(event.getMessage(), channelId, parts));
    }

    private static void copy(Message message, String channelId, List<String> parts) {
        // 차례를 기다리는 동안 티켓이 닫혔다면, 옮기면서 보관된 스레드를 다시 열지 않도록 그만둔다.
        OpenTicket ticket = Ticket.find(channelId);
        if (ticket == null) {
            LOGGER.info("티켓이 닫혀 메시지를 옮기지 않음: channel={}, message={}", channelId, message.getId());
            return;
        }
        ThreadChannel thread = TicketThreads.open(message.getGuild(), ticket);
        if (thread == null) {
            LOGGER.warn("티켓 기록 스레드가 없어 메시지를 옮기지 못함: thread={}, message={}", ticket.threadId(), message.getId());
            return;
        }
        // 글을 옮기지 못해도 첨부파일은 옮긴다.
        try {
            for (String part : parts) {
                Message copied = TicketThreads.send(thread, part);
                Ticket.cacheTicketMessage(channelId, ticket.threadId(), message.getId(), copied.getId());
            }
        } catch (RuntimeException e) {
            LOGGER.error("티켓 메시지를 옮기지 못함: message={}", message.getId(), e);
        }
        for (Message.Attachment attachment : message.getAttachments()) {
            copyAttachment(thread, attachment);
        }
    }

    private static void copyAttachment(ThreadChannel thread, Message.Attachment attachment) {
        long limit = thread.getGuild().getMaxFileSize();
        if (attachment.getSize() > limit) {
            TicketThreads.send(thread, "`" + attachment.getFileName() + "` 파일은 용량이 너무 커서 옮기지 못했습니다. (최대 " + (limit >> 20) + "MB)");
            return;
        }
        try (InputStream data = attachment.getProxy().download().get(DOWNLOAD_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            thread.sendFiles(FileUpload.fromData(data, attachment.getFileName()))
                    .timeout(TicketThreads.REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS).complete();
        } catch (Exception e) {
            LOGGER.error("티켓 첨부파일을 옮기지 못함: {}", attachment.getUrl(), e);
            TicketThreads.send(thread, "`" + attachment.getFileName() + "` 파일을 옮기지 못했습니다.");
        }
    }
}
