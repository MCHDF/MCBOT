package me.mchdf.mcbot.message;

import java.awt.Color;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import me.mchdf.mcbot.database.query.Attachments;
import me.mchdf.mcbot.database.query.Attachments.StoredAttachment;
import me.mchdf.mcbot.database.query.Messages;
import me.mchdf.mcbot.database.query.Messages.StoredMessage;
import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.unions.MessageChannelUnion;
import net.dv8tion.jda.api.events.message.MessageBulkDeleteEvent;
import net.dv8tion.jda.api.events.message.MessageDeleteEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.utils.FileUpload;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 메시지 삭제 기록과 삭제 로그.
 * <ul>
 *     <li>단건 삭제: 메시지마다 임베드 + 첨부파일</li>
 *     <li>일괄 삭제: 요약 임베드 + 전체 내용 txt + 첨부파일</li>
 *     <li>DB에는 deleted_at만 기록하고 행과 파일은 지우지 않음</li>
 * </ul>
 */
public class MessageDelete extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(MessageDelete.class);

    /** 올리자마자 지운 메시지의 첨부파일 다운로드를 기다리는 최대 시간 */
    private static final Duration DOWNLOAD_WAIT = Duration.ofSeconds(10);
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.of("Asia/Seoul"));

    @Override
    public void onMessageDelete(@NotNull MessageDeleteEvent event) {
        if (!event.isFromGuild()) {
            return;
        }

        long messageId = event.getMessageIdLong();
        LOGGER.debug("메시지 삭제({})", messageId);

        // 저장된 적 없는 메시지(수집 비동의 서버, 봇 가동 전 메시지 등)이거나 이미 처리한 삭제면 할 일이 없음
        Optional<StoredMessage> found = Messages.find(messageId);
        if (found.isEmpty() || found.get().isDeleted()) {
            return;
        }
        StoredMessage stored = found.get();

        // 로그 채널 설정과 관계없이 삭제 시각은 항상 기록 (행과 파일은 지우지 않음)
        Messages.markDeleted(messageId, Instant.now());

        TextChannel logCh = deleteLogChannel(event.getGuild());
        if (logCh == null) {
            return;
        }

        Guild guild = event.getGuild();
        MessageChannelUnion channel = event.getChannel();
        Attachments.awaitDownloads(List.of(messageId), DOWNLOAD_WAIT)
                .thenRun(() -> {
                    List<StoredAttachment> attachments = Attachments.findByMessage(messageId);
                    List<String> revisions = Messages.getRevisions(messageId);
                    if (isBlank(stored.content()) && attachments.isEmpty() && revisions.isEmpty()) {
                        LOGGER.debug("메시지, 파일 모두 존재하지 않음 ({})", messageId);
                        return;
                    }
                    guild.getJDA().retrieveUserById(stored.authorId()).queue(
                            user -> sendLog(guild, channel, logCh, stored, user, revisions, attachments),
                            error -> {
                                // 탈퇴·삭제된 계정이어도 ID로 로그는 남김
                                LOGGER.debug("삭제된 메시지의 작성자를 찾지 못했습니다. ({})", stored.authorId());
                                sendLog(guild, channel, logCh, stored, null, revisions, attachments);
                            });
                })
                .exceptionally(error -> {
                    LOGGER.error("메시지 삭제 로그 처리 실패 ({})", messageId, error);
                    return null;
                });
    }

    @Override
    public void onMessageBulkDelete(@NotNull MessageBulkDeleteEvent event) {
        List<Long> ids = event.getMessageIds().stream().map(Long::parseLong).toList();
        List<StoredMessage> messages = Messages.findAll(ids).stream()
                .filter(m -> !m.isDeleted())
                .toList();
        if (messages.isEmpty()) {
            return;
        }
        List<Long> storedIds = messages.stream().map(StoredMessage::id).toList();
        Messages.markDeleted(storedIds, Instant.now());
        LOGGER.debug("메시지 일괄 삭제 {}건 ({})", storedIds.size(), event.getChannel().getId());

        TextChannel logCh = deleteLogChannel(event.getGuild());
        if (logCh == null) {
            return;
        }

        Guild guild = event.getGuild();
        Attachments.awaitDownloads(storedIds, DOWNLOAD_WAIT)
                .thenRun(() -> sendBulkLog(guild, event.getChannel().getAsMention(), logCh, messages))
                .exceptionally(error -> {
                    LOGGER.error("메시지 일괄 삭제 로그 처리 실패 ({})", event.getChannel().getId(), error);
                    return null;
                });
    }

    private static @Nullable TextChannel deleteLogChannel(Guild guild) {
        GuildData data = GuildDataManager.getData().fromGuild(guild);
        if (data == null || !data.hasMessageDeleteLogChannel()) {
            return null;
        }
        return data.getMessageDeleteLogChannel();
    }

    private void sendLog(Guild guild, MessageChannelUnion channel, TextChannel logCh, StoredMessage stored,
                         @Nullable User user, List<String> revisions, List<StoredAttachment> attachments) {
        if (user != null && (user.isBot() || user.isSystem())) {
            return;
        }

        EmbedBuilder embed = new EmbedBuilder()
                .addField("삭제됨", truncate(isBlank(stored.content()) ? "None" : stored.content(), MessageEmbed.VALUE_MAX_LENGTH), false);

        if (!revisions.isEmpty()) {
            embed.addField("[ 수정 전 내용 ]", truncate(numbered(revisions), MessageEmbed.VALUE_MAX_LENGTH), false);
        }

        embed.addField("[ 채널 ]", channel.getAsMention(), true)
                .addField("[ 태그 ]", user != null ? user.getAsMention() : "<@" + stored.authorId() + "> (조회 실패)", true)
                .setColor(Color.RED)
                .setFooter("작성 " + TIME_FORMAT.format(stored.createdAt()))
                .setTimestamp(Instant.now());
        if (user != null) {
            embed.setAuthor(user.getName(), null, user.getEffectiveAvatarUrl());
        } else {
            embed.setAuthor(String.valueOf(stored.authorId()));
        }

        Upload upload = splitUploadable(guild, attachments);
        if (!upload.skipped().isEmpty()) {
            embed.addField("[ 올리지 못한 첨부 ]", truncate(String.join("\n", upload.skipped()), MessageEmbed.VALUE_MAX_LENGTH), false);
        }

        logCh.sendMessageEmbeds(embed.build()).queue(log -> {
            LOGGER.debug("로그 업로드 완료 ({})", log.getId());
            sendFiles(logCh, upload.files(), guild.getMaxFileSize());
        });
    }

    private void sendBulkLog(Guild guild, String channelMention, TextChannel logCh, List<StoredMessage> messages) {
        List<Long> ids = messages.stream().map(StoredMessage::id).toList();
        Map<Long, List<String>> revisions = Messages.getRevisions(ids);

        List<StoredAttachment> allAttachments = new ArrayList<>();
        StringBuilder transcript = new StringBuilder()
                .append("메시지 일괄 삭제 - ").append(channelMention).append(" - ").append(messages.size()).append("건\n")
                .append("시각은 한국 시간(KST) 기준입니다.\n\n");
        Set<Long> authors = new LinkedHashSet<>();

        for (StoredMessage message : messages) {
            authors.add(message.authorId());
            List<StoredAttachment> attachments = Attachments.findByMessage(message.id());
            allAttachments.addAll(attachments);

            transcript.append('[').append(TIME_FORMAT.format(message.createdAt())).append("] ")
                    .append(displayName(guild, message.authorId())).append(" (").append(message.authorId()).append(")")
                    .append(" #").append(message.id()).append('\n');
            transcript.append(indent(isBlank(message.content()) ? "(내용 없음)" : message.content())).append('\n');
            List<String> history = revisions.getOrDefault(message.id(), List.of());
            for (int i = 0; i < history.size(); i++) {
                transcript.append("  ↳ 수정 전 ").append(i + 1).append(": ").append(history.get(i) == null ? "(내용 없음)" : history.get(i)).append('\n');
            }
            for (StoredAttachment attachment : attachments) {
                transcript.append("  ↳ 첨부: ").append(label(attachment)).append('\n');
            }
            transcript.append('\n');
        }

        Upload upload = splitUploadable(guild, allAttachments);

        EmbedBuilder embed = new EmbedBuilder()
                .setTitle("메시지 일괄 삭제")
                .addField("[ 채널 ]", channelMention, true)
                .addField("[ 건수 ]", messages.size() + "건", true)
                .addField("[ 작성자 ]", truncate(authors.stream().map(id -> "<@" + id + ">").collect(Collectors.joining(" ")), MessageEmbed.VALUE_MAX_LENGTH), false)
                .setColor(Color.RED)
                .setTimestamp(Instant.now());
        if (!allAttachments.isEmpty()) {
            embed.addField("[ 첨부 ]", allAttachments.size() + "개" + (upload.skipped().isEmpty() ? "" : " (올리지 못함 " + upload.skipped().size() + "개, txt 참고)"), true);
        }

        String fileName = "deleted-messages-" + TIME_FORMAT.format(Instant.now()).replaceAll("[^0-9]", "") + ".txt";
        logCh.sendMessageEmbeds(embed.build())
                .addFiles(FileUpload.fromData(transcript.toString().getBytes(StandardCharsets.UTF_8), fileName))
                .queue(log -> sendFiles(logCh, upload.files(), guild.getMaxFileSize()));
    }

    private record Upload(List<StoredAttachment> files, List<String> skipped) {
    }

    /** 올릴 수 있는 첨부와, 파일이 없거나 너무 커서 이름만 남길 첨부를 나눕니다. */
    private static Upload splitUploadable(Guild guild, Collection<StoredAttachment> attachments) {
        List<StoredAttachment> files = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        for (StoredAttachment attachment : attachments) {
            Optional<Path> file = attachment.file();
            if (file.isPresent() && fileSize(file.get()) <= guild.getMaxFileSize()) {
                files.add(attachment);
            } else {
                skipped.add(label(attachment) + (file.isPresent() ? " (용량 초과)" : " (파일 없음)"));
            }
        }
        return new Upload(files, skipped);
    }

    /** 메시지 하나에 최대 10개, 합계가 서버 업로드 한도를 넘지 않도록 묶어서 올립니다. */
    private static void sendFiles(TextChannel logCh, List<StoredAttachment> attachments, long maxBytes) {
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

    private static String displayName(Guild guild, long userId) {
        Member member = guild.getMemberById(userId);
        return member != null ? member.getEffectiveName() : "(알 수 없음)";
    }

    private static String numbered(List<String> revisions) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < revisions.size(); i++) {
            String content = revisions.get(i);
            sb.append(i + 1).append(". ").append(isBlank(content) ? "(내용 없음)" : content).append('\n');
        }
        return sb.toString().strip();
    }

    private static String indent(String text) {
        return "  " + text.replace("\n", "\n  ");
    }

    private static String label(StoredAttachment attachment) {
        return (attachment.kind() == Attachments.Kind.STICKER ? "[스티커] " : "") + attachment.fileName();
    }

    private static boolean isBlank(@Nullable String text) {
        return text == null || text.isBlank();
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
