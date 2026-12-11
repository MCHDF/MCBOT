package me.mchdf.mcbot.message;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.database.query.Attachments;
import me.mchdf.mcbot.database.query.Attachments.StoredAttachment;
import me.mchdf.mcbot.database.query.Messages;
import me.mchdf.mcbot.log.CardAttachments;
import me.mchdf.mcbot.log.CardAttachments.Packed;
import me.mchdf.mcbot.log.LogCards;
import me.mchdf.mcbot.log.LogCards.MessageEdit;
import me.mchdf.mcbot.log.LogEvent;
import me.mchdf.mcbot.log.LogRouter;
import net.dv8tion.jda.api.components.container.Container;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.events.message.MessageUpdateEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.utils.FileUpload;

/**
 * 메시지 수정 기록과 수정 로그.
 * <ul>
 *     <li>본문이 바뀌면 이전 내용을 이력에 남기고, 첨부가 빠지면 removed_at을 기록 (행과 파일은 지우지 않음)</li>
 *     <li>로그 카드: 수정 전/후 비교, 긴 본문은 앞부분 + 전체 비교 txt, 빠진 첨부는 구분선 아래에 다시 올림</li>
 * </ul>
 */
public class MessageUpdate extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(MessageUpdate.class);

    /** 올리자마자 수정으로 뺀 첨부의 다운로드를 기다리는 최대 시간 */
    private static final Duration DOWNLOAD_WAIT = Duration.ofSeconds(10);
    /** 카드에 함께 붙는 수정 내역 txt 몫으로 비워 둘 용량 (본문 4,000자 두 개도 충분히 들어감) */
    private static final long TRANSCRIPT_RESERVE = 64 * 1024;

    @Override
    public void onMessageUpdate(@NotNull MessageUpdateEvent event) {

        if (!event.isFromGuild() || event.getAuthor().isBot() || event.getMessage().isWebhookMessage()) {
            return;
        }

        Message m = event.getMessage();
        long messageId = m.getIdLong();
        OffsetDateTime editedAt = m.getTimeEdited() != null ? m.getTimeEdited() : OffsetDateTime.now();

        // 저장된 적 없는 메시지이거나, 본문도 첨부도 그대로면(링크 미리보기 갱신 등) 기록하지 않음
        Optional<Messages.Edit> edit = Messages.edit(messageId, m.getContentDisplay(), editedAt);
        Set<Long> currentIds = m.getAttachments().stream().map(Message.Attachment::getIdLong).collect(Collectors.toSet());
        Set<Long> removedIds = Attachments.markRemoved(messageId, currentIds, editedAt.toInstant()).stream()
                .map(StoredAttachment::id)
                .collect(Collectors.toSet());
        if (edit.isEmpty() && removedIds.isEmpty()) {
            return;
        }

        TextChannel logCh = LogRouter.target(event.getGuild(), LogEvent.MESSAGE_UPDATE, false, event.getGuildChannel());
        if (logCh == null) {
            return;
        }

        Attachments.awaitDownloads(List.of(messageId), DOWNLOAD_WAIT)
                .thenRun(() -> sendLog(event, logCh, edit.orElse(null), removedIds, editedAt))
                .exceptionally(error -> {
                    LOGGER.error("메시지 수정 로그 처리 실패 ({})", messageId, error);
                    return null;
                });
    }

    private static void sendLog(MessageUpdateEvent event, TextChannel logCh, Messages.Edit edit,
                                Set<Long> removedIds, OffsetDateTime editedAt) {
        Message m = event.getMessage();
        long messageId = m.getIdLong();
        long maxBytes = event.getGuild().getMaxFileSize();

        boolean contentChanged = edit != null;
        String before = contentChanged ? edit.previousContent() : m.getContentDisplay();
        String after = contentChanged ? edit.newContent() : m.getContentDisplay();
        int revision = contentChanged ? edit.revision() : Messages.findRevisions(messageId).size();
        FileUpload transcript = contentChanged ? LogCards.editTranscript(messageId, before, after) : null;

        // 다운로드가 끝난 뒤의 저장 경로를 보려고 다시 읽음
        List<StoredAttachment> removed = Attachments.findByMessage(messageId).stream()
                .filter(a -> removedIds.contains(a.id()))
                .toList();
        Set<String> usedNames = new HashSet<>();
        if (transcript != null) usedNames.add(transcript.getName().toLowerCase());
        Packed packed = CardAttachments.pack(removed, maxBytes,
                transcript != null ? 1 : 0, transcript != null ? TRANSCRIPT_RESERVE : 0, usedNames);
        List<String> labels = new ArrayList<>();
        for (StoredAttachment attachment : removed) {
            Long size = attachment.file().map(CardAttachments::fileSize).orElse(attachment.sizeBytes());
            labels.add(CardAttachments.label(attachment) + (size != null ? " " + LogCards.formatSize(size) : ""));
        }

        MessageEdit details = new MessageEdit(contentChanged, before, after, revision, transcript,
                removed.size(), packed.files(), packed.overflow().size(), packed.skipped(), labels);
        Container card = LogCards.messageUpdated(event.getGuildChannel(), event.getAuthor(), messageId, details,
                m.getTimeCreated(), editedAt, m.getJumpUrl());
        LogCards.send(logCh, card).queue(
                log -> CardAttachments.sendFiles(logCh, packed.overflow(), maxBytes),
                error -> {
                    // 파일을 붙인 카드가 거부되면 파일 없이 카드를 보내고 빠진 첨부는 따로 올림
                    LOGGER.warn("수정 로그 카드에 파일을 붙이지 못해 따로 올립니다. ({})", messageId, error);
                    MessageEdit plain = new MessageEdit(contentChanged, before, after, revision, null,
                            removed.size(), List.of(), packed.uploadable().size(), packed.skipped(), labels);
                    LogCards.send(logCh, LogCards.messageUpdated(event.getGuildChannel(), event.getAuthor(), messageId,
                                    plain, m.getTimeCreated(), editedAt, m.getJumpUrl()))
                            .queue(log -> CardAttachments.sendFiles(logCh, packed.uploadable(), maxBytes),
                                    e -> LOGGER.error("메시지 수정 로그를 보내지 못했습니다. ({})", messageId, e));
                });
    }
}
