package me.mchdf.mcbot.log;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.database.query.Attachments;
import me.mchdf.mcbot.database.query.Attachments.StoredAttachment;
import me.mchdf.mcbot.log.LogCards.CardFile;
import me.mchdf.mcbot.log.LogCards.SkippedFile;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.utils.FileUpload;

/**
 * 저장해 둔 첨부를 로그 카드에 붙이는 일 (삭제 로그 · 수정 로그 공용).
 * <p>
 * 카드 한 장에는 파일 {@value Message#MAX_FILE_AMOUNT}개, 합계 서버 업로드 한도까지만 붙이고,
 * 남는 파일은 카드 아래에 이어서 올립니다.
 */
public final class CardAttachments {

    private static final Logger LOGGER = LoggerFactory.getLogger(CardAttachments.class);

    private CardAttachments() {
    }

    /**
     * @param files      카드 안에 붙일 첨부
     * @param overflow   올릴 수 있지만 카드에 다 담지 못해 아래에 이어서 올릴 첨부
     * @param uploadable 올릴 수 있는 첨부 전부 (카드 전송이 거부됐을 때 따로 올리는 용도)
     * @param skipped    파일이 없거나 너무 커서 이름만 남길 첨부
     */
    public record Packed(List<CardFile> files, List<StoredAttachment> overflow,
                         List<StoredAttachment> uploadable, List<SkippedFile> skipped) {
    }

    /**
     * @param maxBytes      서버 업로드 한도
     * @param reservedFiles 카드에 이미 붙일 다른 파일 수 (예: 수정 내역 txt)
     * @param reservedBytes 그 파일들의 크기 합
     * @param usedNames     카드 안에서 이미 쓴 업로드 이름
     */
    public static Packed pack(Collection<StoredAttachment> attachments, long maxBytes,
                              int reservedFiles, long reservedBytes, Set<String> usedNames) {
        List<StoredAttachment> uploadable = new ArrayList<>();
        List<SkippedFile> skipped = new ArrayList<>();
        for (StoredAttachment attachment : attachments) {
            Optional<Path> file = attachment.file();
            if (file.isEmpty()) {
                skipped.add(new SkippedFile(label(attachment), attachment.sizeBytes(), "파일이 저장되지 않아 이름만 남겨요"));
            } else if (fileSize(file.get()) > maxBytes) {
                skipped.add(new SkippedFile(label(attachment), fileSize(file.get()), "업로드 한도를 넘어 이름과 크기만 남겨요"));
            } else {
                uploadable.add(attachment);
            }
        }

        List<CardFile> files = new ArrayList<>();
        int slots = Message.MAX_FILE_AMOUNT - reservedFiles;
        long bytes = reservedBytes;
        int i = 0;
        for (; i < uploadable.size(); i++) {
            StoredAttachment attachment = uploadable.get(i);
            Path file = attachment.file().orElseThrow();
            long size = fileSize(file);
            if (files.size() >= slots || bytes + size > maxBytes) break;
            files.add(new CardFile(FileUpload.fromData(file, LogCards.uploadName(attachment.displayName(), usedNames)),
                    attachment.isMedia(), attachment.isSpoiler()));
            bytes += size;
        }
        return new Packed(files, List.copyOf(uploadable.subList(i, uploadable.size())), uploadable, skipped);
    }

    /** 메시지 하나에 최대 10개, 합계가 서버 업로드 한도를 넘지 않도록 묶어서 올립니다. */
    public static void sendFiles(TextChannel logCh, List<StoredAttachment> attachments, long maxBytes) {
        List<FileUpload> batch = new ArrayList<>();
        long batchBytes = 0;
        for (StoredAttachment attachment : attachments) {
            Optional<Path> found = attachment.file();
            if (found.isEmpty()) continue;
            Path file = found.get();
            long size = fileSize(file);
            if (!batch.isEmpty() && (batch.size() == Message.MAX_FILE_AMOUNT || batchBytes + size > maxBytes)) {
                queueFiles(logCh, batch);
                batch = new ArrayList<>();
                batchBytes = 0;
            }
            batch.add(FileUpload.fromData(file, attachment.displayName()).asSpoiler(attachment.isSpoiler()));
            batchBytes += size;
        }
        if (!batch.isEmpty()) {
            queueFiles(logCh, batch);
        }
    }

    private static void queueFiles(TextChannel logCh, List<FileUpload> files) {
        logCh.sendFiles(files).queue(null,
                error -> LOGGER.error("로그 첨부파일을 올리지 못했습니다. ({}, {}개)", logCh.getId(), files.size(), error));
    }

    public static String label(StoredAttachment attachment) {
        return (attachment.kind() == Attachments.Kind.STICKER ? "[스티커] " : "") + attachment.displayName();
    }

    public static long fileSize(Path file) {
        try {
            return Files.size(file);
        } catch (Exception e) {
            return Long.MAX_VALUE;
        }
    }
}
