package me.mchdf.mcbot.message;

import java.awt.Color;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import me.mchdf.mcbot.database.query.Attachments;
import me.mchdf.mcbot.database.query.Attachments.StoredAttachment;
import me.mchdf.mcbot.database.query.Messages;
import me.mchdf.mcbot.database.query.Messages.StoredMessage;
import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.events.message.MessageDeleteEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.utils.FileUpload;

import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MessageDelete extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(MessageDelete.class);

    @Override
    public void onMessageDelete(@NotNull MessageDeleteEvent event) {
        if (!event.isFromGuild()) {
            return;
        }

        long messageId = event.getMessageIdLong();
        LOGGER.debug("메시지 삭제({})", messageId);

        // 저장된 적 없는 메시지(수집 비동의 서버, 봇 가동 전 메시지 등)는 할 일이 없음
        Optional<StoredMessage> found = Messages.find(messageId);
        if (found.isEmpty()) {
            return;
        }
        StoredMessage stored = found.get();

        // 로그 채널 설정과 관계없이 삭제 시각은 항상 기록 (행과 파일은 지우지 않음)
        Messages.markDeleted(messageId, Instant.now());

        GuildData data = GuildDataManager.getData().fromGuild(event.getGuild());
        if (!data.hasMessageDeleteLogChannel()) {
            LOGGER.debug("메시지 삭제 로그 채널 없음 ({})", event.getGuild().getId());
            return;
        }
        TextChannel logCh = data.getMessageDeleteLogChannel();
        if (logCh == null) {
            return;
        }

        List<StoredAttachment> attachments = Attachments.findByMessage(messageId);
        String content = stored.content();
        if ((content == null || content.isBlank()) && attachments.isEmpty()) {
            LOGGER.debug("메시지, 파일 모두 존재하지 않음 ({})", messageId);
            return;
        }

        event.getJDA().retrieveUserById(stored.authorId()).queue(
                user -> sendLog(event, logCh, user, content, attachments),
                error -> LOGGER.warn("삭제된 메시지의 작성자를 찾지 못했습니다. ({})", stored.authorId(), error)
        );
    }

    private void sendLog(MessageDeleteEvent event, TextChannel logCh, User user, String content, List<StoredAttachment> attachments) {
        if (user.isBot() || user.isSystem()) {
            return;
        }

        EmbedBuilder embed = new EmbedBuilder()
                .addField("삭제됨", truncate(content == null || content.isBlank() ? "None" : content, MessageEmbed.VALUE_MAX_LENGTH), false)
                .addField("[ 채널 ]", event.getChannel().getAsMention(), true)
                .addField("[ 태그 ]", user.getAsMention(), true)
                .setColor(Color.RED)
                .setAuthor(user.getName(), null, user.getEffectiveAvatarUrl())
                .setTimestamp(Instant.now());

        // 올릴 수 없는 항목(파일이 없거나 너무 큼)은 이름만 남김
        Guild guild = event.getGuild();
        List<StoredAttachment> uploadable = new ArrayList<>();
        List<String> notUploaded = new ArrayList<>();
        for (StoredAttachment attachment : attachments) {
            Optional<Path> file = attachment.file();
            if (file.isPresent() && fileSize(file.get()) <= guild.getMaxFileSize()) {
                uploadable.add(attachment);
            } else {
                notUploaded.add(label(attachment) + (file.isPresent() ? " (용량 초과)" : " (파일 없음)"));
            }
        }
        if (!notUploaded.isEmpty()) {
            embed.addField("[ 올리지 못한 첨부 ]",
                    truncate(notUploaded.stream().collect(Collectors.joining("\n")), MessageEmbed.VALUE_MAX_LENGTH), false);
        }

        logCh.sendMessageEmbeds(embed.build()).queue(log -> {
            LOGGER.debug("로그 업로드 완료 ({})", log.getId());
            sendFiles(logCh, uploadable, guild.getMaxFileSize());
        });
    }

    /** 메시지 하나에 최대 10개, 합계가 서버 업로드 한도를 넘지 않도록 묶어서 올립니다. */
    private void sendFiles(TextChannel logCh, List<StoredAttachment> attachments, long maxBytes) {
        List<FileUpload> batch = new ArrayList<>();
        long batchBytes = 0;
        for (StoredAttachment attachment : attachments) {
            Optional<Path> found = attachment.file();
            if (found.isEmpty()) continue;
            Path file = found.get();
            long size = fileSize(file);
            if (!batch.isEmpty() && (batch.size() == Message.MAX_FILE_AMOUNT || batchBytes + size > maxBytes)) {
                logCh.sendFiles(batch).queue();
                batch = new ArrayList<>();
                batchBytes = 0;
            }
            batch.add(FileUpload.fromData(file, attachment.fileName()));
            batchBytes += size;
        }
        if (!batch.isEmpty()) {
            logCh.sendFiles(batch).queue();
        }
    }

    private static String label(StoredAttachment attachment) {
        return (attachment.kind() == Attachments.Kind.STICKER ? "[스티커] " : "") + attachment.fileName();
    }

    private static long fileSize(Path file) {
        try {
            return Files.size(file);
        } catch (Exception e) {
            return Long.MAX_VALUE;
        }
    }

    private static String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }
}
