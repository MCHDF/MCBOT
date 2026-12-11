package me.mchdf.mcbot.database.query;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.database.SQLQuery;
import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.sticker.Sticker;
import net.dv8tion.jda.api.entities.sticker.StickerItem;
import net.dv8tion.jda.api.utils.FileProxy;

/**
 * 첨부파일 저장소 ({@code message_attachments}).
 * <p>
 * 일반 첨부파일과 스티커를 모두 다루며, {@link Kind}로 구분합니다.
 * 파일은 {@code ATTACHMENT_DIR/<길드>/<채널>/<메시지>/<Discord ID>_<파일 이름>}에 저장하고,
 * DB에는 저장 루트 기준 상대경로를 기록합니다.
 * 메시지가 삭제돼도 파일은 지우지 않습니다. (보관 기간 정책은 별도)
 */
public final class Attachments {

    private static final Logger LOGGER = LoggerFactory.getLogger(Attachments.class);
    private static final int MAX_FILE_NAME = 150;

    /** 메시지별로 아직 끝나지 않은 다운로드 */
    private static final Map<Long, Set<CompletableFuture<?>>> PENDING = new ConcurrentHashMap<>();

    private Attachments() {
    }

    public enum Kind {ATTACHMENT, STICKER}

    public record StoredAttachment(
            long id,
            long messageId,
            @Nullable Long discordId,
            @NotNull Kind kind,
            @NotNull String fileName,
            @Nullable String url,
            @Nullable String contentType,
            @Nullable Long sizeBytes,
            @Nullable String storagePath,
            @Nullable Instant removedAt,
            @Nullable Instant purgedAt
    ) {
        /** 디스크에 남아 있는 파일. 저장되지 않았거나 지워졌으면 비어 있음. */
        public @NotNull Optional<Path> file() {
            Path root = root();
            if (root == null || storagePath == null || purgedAt != null) return Optional.empty();
            Path path = root.resolve(storagePath).normalize();
            return path.startsWith(root) && Files.isRegularFile(path) ? Optional.of(path) : Optional.empty();
        }

        /** 수정으로 메시지에서 빠진 첨부인지 */
        public boolean isRemoved() {
            return removedAt != null;
        }

        /** Discord는 스포일러 첨부의 파일 이름 앞에 SPOILER_를 붙임 */
        public boolean isSpoiler() {
            return fileName.startsWith(SPOILER_PREFIX);
        }

        /** SPOILER_를 뗀 원래 파일 이름 */
        public @NotNull String displayName() {
            return isSpoiler() ? fileName.substring(SPOILER_PREFIX.length()) : fileName;
        }

        /** 갤러리로 보여 줄 이미지·영상인지 (Lottie 스티커 등은 파일로) */
        public boolean isMedia() {
            if (contentType != null) {
                return contentType.startsWith("image/") || contentType.startsWith("video/");
            }
            return fileName.toLowerCase().matches(".*\\.(png|jpe?g|gif|webp|avif|mp4|mov|webm)$");
        }
    }

    private static final String SPOILER_PREFIX = "SPOILER_";

    /**
     * 메시지의 첨부파일과 스티커를 기록하고, 저장 루트가 설정돼 있으면 파일을 내려받습니다.
     * {@link Messages#save(Message)} 다음에 호출해야 합니다. (외래 키)
     */
    public static void save(@NotNull Message message) {
        for (Message.Attachment attachment : message.getAttachments()) {
            Optional<Long> rowId = insert(message.getIdLong(), attachment.getIdLong(), Kind.ATTACHMENT,
                    attachment.getFileName(), null, attachment.getContentType(), (long) attachment.getSize());
            rowId.ifPresent(id -> download(id, message, attachment.getIdLong(), attachment.getFileName(), attachment.getProxy()));
        }

        for (StickerItem sticker : message.getStickers()) {
            Sticker.StickerFormat format = sticker.getFormatType();
            String fileName = sticker.getName() + "." + format.getExtension();
            Optional<Long> rowId = insert(message.getIdLong(), sticker.getIdLong(), Kind.STICKER,
                    fileName, sticker.getIconUrl(), contentType(format), null);
            if (format != Sticker.StickerFormat.UNKNOWN) {
                rowId.ifPresent(id -> download(id, message, sticker.getIdLong(), fileName, sticker.getIcon()));
            }
        }
    }

    private static final String COLUMNS =
            "id, message_id, discord_id, kind, file_name, url, content_type, size_bytes, storage_path, removed_at, purged_at";

    /** 메시지의 모든 첨부 (수정으로 빠진 첨부 포함, 기록 순) */
    public static @NotNull List<StoredAttachment> findByMessage(long messageId) {
        List<StoredAttachment> result = new ArrayList<>();
        try (
                Connection connection = SQLDataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(
                        "SELECT " + COLUMNS + " FROM message_attachments WHERE message_id = ? ORDER BY id")
        ) {
            select.setLong(1, messageId);
            try (ResultSet rs = select.executeQuery()) {
                while (rs.next()) {
                    result.add(read(rs));
                }
            }
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return result;
    }

    /**
     * 수정된 메시지에서 빠진 첨부를 찾아 {@code removed_at}을 기록합니다.
     * 스티커와 디스크에서만 복구된 행(discord_id 없음)은 대상이 아니고, 이미 빠진 것으로 기록된 첨부는 다시 돌려주지 않습니다.
     *
     * @param currentIds 수정 후 메시지에 남아 있는 첨부의 Discord ID
     * @return 이번 수정으로 새로 빠진 첨부
     */
    public static @NotNull List<StoredAttachment> markRemoved(long messageId, @NotNull Set<Long> currentIds, @NotNull Instant removedAt) {
        List<StoredAttachment> removed = new ArrayList<>();
        try (Connection connection = SQLDataSource.getConnection()) {
            boolean autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement select = connection.prepareStatement(
                        "SELECT " + COLUMNS + " FROM message_attachments "
                                + "WHERE message_id = ? AND kind = 'ATTACHMENT' AND discord_id IS NOT NULL AND removed_at IS NULL "
                                + "ORDER BY id FOR UPDATE")) {
                    select.setLong(1, messageId);
                    try (ResultSet rs = select.executeQuery()) {
                        while (rs.next()) {
                            StoredAttachment attachment = read(rs);
                            if (!currentIds.contains(attachment.discordId())) {
                                removed.add(attachment);
                            }
                        }
                    }
                }
                if (!removed.isEmpty()) {
                    try (PreparedStatement update = connection.prepareStatement(
                            "UPDATE message_attachments SET removed_at = ? WHERE id = ?")) {
                        LocalDateTime at = LocalDateTime.ofInstant(removedAt, ZoneOffset.UTC);
                        for (StoredAttachment attachment : removed) {
                            update.setObject(1, at);
                            update.setLong(2, attachment.id());
                            update.addBatch();
                        }
                        update.executeBatch();
                    }
                }
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(autoCommit);
            }
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
            return List.of();
        }
        return removed;
    }

    private static StoredAttachment read(ResultSet rs) throws SQLException {
        return new StoredAttachment(
                rs.getLong("id"),
                rs.getLong("message_id"),
                rs.getObject("discord_id", Long.class),
                Kind.valueOf(rs.getString("kind")),
                rs.getString("file_name"),
                rs.getString("url"),
                rs.getString("content_type"),
                rs.getObject("size_bytes", Long.class),
                rs.getString("storage_path"),
                toInstant(rs.getObject("removed_at", LocalDateTime.class)),
                toInstant(rs.getObject("purged_at", LocalDateTime.class))
        );
    }

    private static @Nullable Instant toInstant(@Nullable LocalDateTime utc) {
        return utc == null ? null : utc.toInstant(ZoneOffset.UTC);
    }

    /** @return 새로 기록했으면 행 ID, 이미 기록돼 있으면 비어 있음 */
    private static Optional<Long> insert(long messageId, long discordId, Kind kind, String fileName,
                                         @Nullable String url, @Nullable String contentType, @Nullable Long size) {
        try (
                Connection connection = SQLDataSource.getConnection();
                PreparedStatement insert = connection.prepareStatement(
                        "INSERT IGNORE INTO message_attachments (message_id, discord_id, kind, file_name, url, content_type, size_bytes) "
                                + "VALUES (?,?,?,?,?,?,?)",
                        Statement.RETURN_GENERATED_KEYS)
        ) {
            insert.setLong(1, messageId);
            insert.setLong(2, discordId);
            insert.setString(3, kind.name());
            insert.setString(4, truncate(fileName, 255));
            insert.setString(5, url);
            insert.setString(6, contentType);
            if (size == null) insert.setNull(7, Types.BIGINT);
            else insert.setLong(7, size);
            if (insert.executeUpdate() == 0) return Optional.empty();
            try (ResultSet keys = insert.getGeneratedKeys()) {
                if (keys.next()) return Optional.of(keys.getLong(1));
            }
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return Optional.empty();
    }

    private static void download(long rowId, Message message, long discordId, String fileName, FileProxy proxy) {
        Path root = root();
        if (root == null) return;

        String relative = message.getGuildId() + "/" + message.getChannelId() + "/" + message.getId() + "/"
                + discordId + "_" + sanitize(fileName);
        Path target = root.resolve(relative).normalize();
        if (!target.startsWith(root)) {
            LOGGER.warn("저장 루트 밖의 경로는 쓰지 않습니다: {}", relative);
            return;
        }

        CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
            try {
                Files.createDirectories(target.getParent());
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }).thenCompose(ignored -> proxy.downloadToPath(target)).whenComplete((path, error) -> {
            if (error != null) {
                LOGGER.error("첨부파일을 내려받지 못했습니다. ({})", relative, error);
                return;
            }
            markStored(rowId, relative, path);
            LOGGER.info("첨부파일 저장 완료 ({})", relative);
        }).thenApply(path -> null);
        track(message.getIdLong(), future);
    }

    private static void track(long messageId, CompletableFuture<?> future) {
        PENDING.computeIfAbsent(messageId, k -> ConcurrentHashMap.newKeySet()).add(future);
        future.whenComplete((r, e) -> PENDING.computeIfPresent(messageId, (k, set) -> {
            set.remove(future);
            return set.isEmpty() ? null : set;
        }));
    }

    /**
     * 메시지들의 진행 중인 다운로드가 끝날 때까지 기다립니다. (실패해도 완료로 간주)
     * 올리자마자 지운 메시지도 삭제 로그에 파일이 담기도록 하기 위함입니다.
     */
    public static @NotNull CompletableFuture<Void> awaitDownloads(@NotNull Collection<Long> messageIds, @NotNull Duration timeout) {
        CompletableFuture<?>[] pending = messageIds.stream()
                .map(PENDING::get)
                .filter(Objects::nonNull)
                .flatMap(Set::stream)
                .toArray(CompletableFuture[]::new);
        if (pending.length == 0) return CompletableFuture.completedFuture(null);
        return CompletableFuture.allOf(pending)
                .handle((r, e) -> (Void) null)
                .completeOnTimeout(null, timeout.toMillis(), TimeUnit.MILLISECONDS);
    }

    private static void markStored(long rowId, String relative, Path path) {
        try (
                Connection connection = SQLDataSource.getConnection();
                PreparedStatement update = connection.prepareStatement(
                        "UPDATE message_attachments SET storage_path = ?, size_bytes = ?, stored_at = ? WHERE id = ?")
        ) {
            update.setString(1, relative);
            update.setLong(2, Files.size(path));
            update.setObject(3, LocalDateTime.now(ZoneOffset.UTC));
            update.setLong(4, rowId);
            update.executeUpdate();
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        } catch (Exception e) {
            LOGGER.error("첨부파일 저장 기록 실패 ({})", relative, e);
        }
    }

    static @Nullable Path root() {
        String dir = Config.ATTACHMENT_DIR;
        if (dir == null || dir.isBlank()) return null;
        return Path.of(dir).toAbsolutePath().normalize();
    }

    /** 경로 구분자, 제어 문자 등을 '_'로 바꾸고 길이를 제한합니다. */
    static String sanitize(String fileName) {
        String cleaned = fileName.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").replaceAll("^\\.+", "_").strip();
        if (cleaned.isEmpty()) cleaned = "file";
        return truncate(cleaned, MAX_FILE_NAME);
    }

    private static String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max);
    }

    private static @Nullable String contentType(Sticker.StickerFormat format) {
        return switch (format) {
            case PNG -> "image/png";
            case APNG -> "image/apng";
            case GIF -> "image/gif";
            case LOTTIE -> "application/json";
            default -> null;
        };
    }
}
