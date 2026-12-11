package me.mchdf.mcbot.message;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import me.mchdf.mcbot.database.query.Attachments;
import me.mchdf.mcbot.database.query.Attachments.StoredAttachment;
import me.mchdf.mcbot.database.query.Messages;
import me.mchdf.mcbot.database.query.Messages.StoredMessage;
import me.mchdf.mcbot.log.LogCards;
import me.mchdf.mcbot.log.CardAttachments;
import me.mchdf.mcbot.log.CardAttachments.Packed;
import me.mchdf.mcbot.log.LogEvent;
import me.mchdf.mcbot.log.LogRouter;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.audit.ActionType;
import net.dv8tion.jda.api.audit.AuditLogEntry;
import net.dv8tion.jda.api.audit.AuditLogOption;
import net.dv8tion.jda.api.components.container.Container;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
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
 *     <li>단건 삭제: 메시지마다 카드(삭제한 사람은 감사 로그로 찾을 수 있을 때만) + 첨부파일</li>
 *     <li>대량 삭제: 요약 카드(전체 내용 txt 포함) + 첨부파일</li>
 *     <li>DB에는 deleted_at만 기록하고 행과 파일은 지우지 않음</li>
 * </ul>
 */
public class MessageDelete extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(MessageDelete.class);

    /** 올리자마자 지운 메시지의 첨부파일 다운로드를 기다리는 최대 시간 */
    private static final Duration DOWNLOAD_WAIT = Duration.ofSeconds(10);
    /** 감사 로그 항목을 이번 삭제로 볼 최대 시간 (다운로드 대기 시간 포함) */
    private static final Duration DELETER_WINDOW = Duration.ofSeconds(30);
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

        TextChannel logCh = LogRouter.target(event.getGuild(), LogEvent.MESSAGE_DELETE, false, event.getGuildChannel());
        if (logCh == null) {
            return;
        }

        Guild guild = event.getGuild();
        GuildChannel channel = event.getGuildChannel();
        Attachments.awaitDownloads(List.of(messageId), DOWNLOAD_WAIT)
                .thenRun(() -> {
                    List<StoredAttachment> attachments = currentAttachments(messageId);
                    List<String> revisions = Messages.getRevisions(messageId);
                    if (isBlank(stored.content()) && attachments.isEmpty() && revisions.isEmpty()) {
                        LOGGER.debug("메시지, 파일 모두 존재하지 않음 ({})", messageId);
                        return;
                    }
                    guild.getJDA().retrieveUserById(stored.authorId()).queue(
                            user -> findDeleter(guild, channel.getIdLong(), stored.authorId(),
                                    deleter -> sendLog(guild, channel, logCh, stored, user, deleter, revisions, attachments)),
                            error -> {
                                // 탈퇴·삭제된 계정이어도 ID로 로그는 남김
                                LOGGER.debug("삭제된 메시지의 작성자를 찾지 못했습니다. ({})", stored.authorId());
                                findDeleter(guild, channel.getIdLong(), stored.authorId(),
                                        deleter -> sendLog(guild, channel, logCh, stored, null, deleter, revisions, attachments));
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

        TextChannel logCh = LogRouter.target(event.getGuild(), LogEvent.MESSAGE_BULK_DELETE, false, event.getChannel());
        if (logCh == null) {
            return;
        }

        Guild guild = event.getGuild();
        Attachments.awaitDownloads(storedIds, DOWNLOAD_WAIT)
                .thenRun(() -> sendBulkLog(guild, event.getChannel(), logCh, messages))
                .exceptionally(error -> {
                    LOGGER.error("메시지 일괄 삭제 로그 처리 실패 ({})", event.getChannel().getId(), error);
                    return null;
                });
    }

    /**
     * 감사 로그에서 이 메시지를 지운 사람을 찾습니다. 다른 사람의 메시지를 지운 경우에만 기록되고,
     * 같은 사람이 잇달아 지우면 기존 항목에 합쳐지므로 찾지 못할 수 있습니다. (못 찾으면 callback에 null)
     */
    private static void findDeleter(Guild guild, long channelId, long authorId, Consumer<User> callback) {
        if (!guild.getSelfMember().hasPermission(Permission.VIEW_AUDIT_LOGS)) {
            callback.accept(null);
            return;
        }
        guild.retrieveAuditLogs().type(ActionType.MESSAGE_DELETE).limit(10).queue(entries -> {
            Instant since = Instant.now().minus(DELETER_WINDOW);
            User deleter = entries.stream()
                    .filter(entry -> entry.getTargetIdLong() == authorId)
                    .filter(entry -> String.valueOf(channelId).equals(String.valueOf((Object) entry.getOption(AuditLogOption.CHANNEL))))
                    .filter(entry -> entry.getTimeCreated().toInstant().isAfter(since))
                    .map(AuditLogEntry::getUser)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .orElse(null);
            callback.accept(deleter);
        }, error -> {
            LOGGER.debug("감사 로그 조회 실패 ({})", guild.getId(), error);
            callback.accept(null);
        });
    }

    private void sendLog(Guild guild, GuildChannel channel, TextChannel logCh, StoredMessage stored,
                         @Nullable User user, @Nullable User deleter, List<String> revisions, List<StoredAttachment> attachments) {
        if (user != null && (user.isBot() || user.isSystem())) {
            return;
        }

        long maxBytes = guild.getMaxFileSize();
        Packed packed = CardAttachments.pack(attachments, maxBytes, 0, 0, new HashSet<>());

        OffsetDateTime createdAt = stored.createdAt().atOffset(ZoneOffset.UTC);
        Container card = LogCards.messageDeleted(channel, stored.authorId(), user, deleter, stored.content(), revisions,
                createdAt, attachments.size(), packed.files(), packed.overflow().size(), packed.skipped());
        LogCards.send(logCh, card).queue(log -> {
            LOGGER.debug("로그 업로드 완료 ({})", log.getId());
            CardAttachments.sendFiles(logCh, packed.overflow(), maxBytes);
        }, error -> {
            // 첨부를 붙인 카드가 거부되면(파일 이름 참조 불일치 등) 카드와 파일을 따로 올림
            LOGGER.warn("삭제 로그 카드에 첨부를 붙이지 못해 따로 올립니다. ({})", stored.id(), error);
            Container plain = LogCards.messageDeleted(channel, stored.authorId(), user, deleter, stored.content(), revisions,
                    createdAt, attachments.size(), List.of(), packed.uploadable().size(), packed.skipped());
            LogCards.send(logCh, plain).queue(log -> CardAttachments.sendFiles(logCh, packed.uploadable(), maxBytes),
                    e -> LOGGER.error("메시지 삭제 로그를 보내지 못했습니다. ({})", stored.id(), e));
        });
    }

    private void sendBulkLog(Guild guild, GuildChannel channel, TextChannel logCh, List<StoredMessage> messages) {
        String channelMention = channel.getAsMention();
        List<Long> ids = messages.stream().map(StoredMessage::id).toList();
        Map<Long, List<String>> revisions = Messages.getRevisions(ids);

        List<StoredAttachment> allAttachments = new ArrayList<>();
        StringBuilder transcript = new StringBuilder()
                .append("메시지 일괄 삭제 - ").append(channelMention).append(" - ").append(messages.size()).append("건\n")
                .append("시각은 한국 시간(KST) 기준입니다.\n\n");
        Set<Long> authors = new LinkedHashSet<>();

        for (StoredMessage message : messages) {
            authors.add(message.authorId());
            List<StoredAttachment> attachments = currentAttachments(message.id());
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
                transcript.append("  ↳ 첨부: ").append(CardAttachments.label(attachment)).append('\n');
            }
            transcript.append('\n');
        }

        // 대량 삭제 카드에는 txt만 붙이고, 첨부는 모두 아래에 이어서 올림
        long maxBytes = guild.getMaxFileSize();
        Packed packed = CardAttachments.pack(allAttachments, maxBytes, Message.MAX_FILE_AMOUNT, 0, new HashSet<>());

        String fileName = "deleted-messages-" + TIME_FORMAT.format(Instant.now()).replaceAll("[^0-9]", "") + ".txt";
        FileUpload transcriptFile = FileUpload.fromData(transcript.toString().getBytes(StandardCharsets.UTF_8), fileName);
        Container card = LogCards.messagesBulkDeleted(channel, messages.size(), authors, transcriptFile,
                allAttachments.size(), packed.skipped().size());
        LogCards.send(logCh, card).queue(log -> CardAttachments.sendFiles(logCh, packed.uploadable(), maxBytes));
    }

    /** 삭제 시점에 메시지에 붙어 있던 첨부 (수정으로 빠진 첨부는 수정 로그에 이미 남았으므로 제외) */
    private static List<StoredAttachment> currentAttachments(long messageId) {
        return Attachments.findByMessage(messageId).stream().filter(a -> !a.isRemoved()).toList();
    }

    private static String displayName(Guild guild, long userId) {
        Member member = guild.getMemberById(userId);
        return member != null ? member.getEffectiveName() : "(알 수 없음)";
    }

    private static String indent(String text) {
        return "  " + text.replace("\n", "\n  ");
    }

    private static boolean isBlank(@Nullable String text) {
        return text == null || text.isBlank();
    }

}
