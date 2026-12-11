package me.mchdf.mcbot.database.query;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.database.SQLQuery;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;

/**
 * 메시지 저장소 ({@code messages}, {@code message_revisions}).
 * <ul>
 *     <li>모든 시각은 UTC로 저장합니다.</li>
 *     <li>수정되면 이전 내용을 {@code message_revisions}에 쌓습니다.</li>
 *     <li>삭제되면 행을 지우지 않고 {@code deleted_at}만 기록합니다.</li>
 * </ul>
 */
public final class Messages {

    private static final Logger LOGGER = LoggerFactory.getLogger(Messages.class);

    private Messages() {
    }

    /** 저장된 메시지 한 건. */
    public record StoredMessage(
            long id,
            @Nullable Long guildId,
            long channelId,
            long authorId,
            @Nullable String content,
            @NotNull Instant createdAt,
            @Nullable Instant editedAt,
            @Nullable Instant deletedAt
    ) {
        public boolean isDeleted() {
            return deletedAt != null;
        }
    }

    /**
     * 새 메시지를 저장합니다. 첨부파일이나 스티커만 있는 메시지도 행을 만듭니다.
     * 이미 저장된 메시지라면 아무것도 하지 않습니다.
     */
    public static void save(@NotNull Message message) {
        String content = message.getContentDisplay();
        try (
                Connection connection = SQLDataSource.getConnection();
                PreparedStatement insert = connection.prepareStatement(
                        "INSERT IGNORE INTO messages (id, guild_id, channel_id, author_id, content, created_at) VALUES (?,?,?,?,?,?)")
        ) {
            insert.setLong(1, message.getIdLong());
            if (message.isFromGuild()) {
                insert.setLong(2, message.getGuildIdLong());
            } else {
                insert.setNull(2, java.sql.Types.BIGINT);
            }
            insert.setLong(3, message.getChannelIdLong());
            insert.setLong(4, message.getAuthor().getIdLong());
            insert.setString(5, content.isEmpty() ? null : content);
            insert.setObject(6, utc(message.getTimeCreated()));
            insert.executeUpdate();
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
    }

    public static @NotNull Optional<StoredMessage> find(long messageId) {
        try (
                Connection connection = SQLDataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(
                        "SELECT id, guild_id, channel_id, author_id, content, created_at, edited_at, deleted_at FROM messages WHERE id = ?")
        ) {
            select.setLong(1, messageId);
            try (ResultSet rs = select.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(map(rs));
                }
            }
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return Optional.empty();
    }

    /** 여러 메시지를 한 번에 가져옵니다. 저장되지 않은 ID는 결과에서 빠지며, 작성 시각 순으로 정렬됩니다. */
    public static @NotNull List<StoredMessage> findAll(@NotNull Collection<Long> messageIds) {
        List<StoredMessage> result = new ArrayList<>();
        if (messageIds.isEmpty()) return result;
        String placeholders = String.join(",", Collections.nCopies(messageIds.size(), "?"));
        try (
                Connection connection = SQLDataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(
                        "SELECT id, guild_id, channel_id, author_id, content, created_at, edited_at, deleted_at FROM messages "
                                + "WHERE id IN (" + placeholders + ") ORDER BY created_at, id")
        ) {
            int i = 1;
            for (long id : messageIds) {
                select.setLong(i++, id);
            }
            try (ResultSet rs = select.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return result;
    }

    private static StoredMessage map(ResultSet rs) throws SQLException {
        return new StoredMessage(
                rs.getLong("id"),
                rs.getObject("guild_id", Long.class),
                rs.getLong("channel_id"),
                rs.getLong("author_id"),
                rs.getString("content"),
                toInstant(rs.getObject("created_at", LocalDateTime.class)),
                toInstant(rs.getObject("edited_at", LocalDateTime.class)),
                toInstant(rs.getObject("deleted_at", LocalDateTime.class))
        );
    }

    /**
     * 수정 결과. {@code previousContent}는 수정되기 전 내용입니다.
     *
     * @param revision 몇 번째 수정인지 (1부터)
     */
    public record Edit(@Nullable String previousContent, @Nullable String newContent, int revision) {
    }

    /**
     * 수정 이력 한 건.
     *
     * @param content    이 수정으로 바뀌기 전 내용
     * @param replacedAt 다음 내용으로 바뀐 시각
     */
    public record Revision(int revision, @Nullable String content, @NotNull Instant replacedAt) {
    }

    /**
     * 메시지 수정을 기록합니다. 이전 내용은 {@code message_revisions}에 남깁니다.
     *
     * @return 저장된 메시지가 없거나 내용이 바뀌지 않았으면(예: 링크 미리보기 갱신) 비어 있음
     */
    public static @NotNull Optional<Edit> edit(long messageId, @NotNull String newContent, @NotNull OffsetDateTime editedAt) {
        String normalized = newContent.isEmpty() ? null : newContent;
        LocalDateTime editedAtUtc = utc(editedAt);
        try (Connection connection = SQLDataSource.getConnection()) {
            boolean autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                String previous;
                try (PreparedStatement lock = connection.prepareStatement(
                        "SELECT content FROM messages WHERE id = ? FOR UPDATE")) {
                    lock.setLong(1, messageId);
                    try (ResultSet rs = lock.executeQuery()) {
                        if (!rs.next()) {
                            connection.rollback();
                            return Optional.empty();
                        }
                        previous = rs.getString("content");
                    }
                }

                if (Objects.equals(previous, normalized)) {
                    connection.rollback();
                    return Optional.empty();
                }

                try (PreparedStatement revision = connection.prepareStatement(
                        "INSERT INTO message_revisions (message_id, revision, content, replaced_at) "
                                + "SELECT ?, COALESCE(MAX(revision), 0) + 1, ?, ? FROM message_revisions WHERE message_id = ?")) {
                    revision.setLong(1, messageId);
                    revision.setString(2, previous);
                    revision.setObject(3, editedAtUtc);
                    revision.setLong(4, messageId);
                    revision.executeUpdate();
                }

                int number = 0;
                try (PreparedStatement count = connection.prepareStatement(
                        "SELECT MAX(revision) FROM message_revisions WHERE message_id = ?")) {
                    count.setLong(1, messageId);
                    try (ResultSet rs = count.executeQuery()) {
                        if (rs.next()) number = rs.getInt(1);
                    }
                }

                try (PreparedStatement update = connection.prepareStatement(
                        "UPDATE messages SET content = ?, edited_at = ? WHERE id = ?")) {
                    update.setString(1, normalized);
                    update.setObject(2, editedAtUtc);
                    update.setLong(3, messageId);
                    update.executeUpdate();
                }

                connection.commit();
                return Optional.of(new Edit(previous, normalized, number));
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(autoCommit);
            }
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return Optional.empty();
    }

    /** 삭제 시각을 기록합니다. 이미 삭제로 표시된 메시지는 그대로 둡니다. */
    public static void markDeleted(long messageId, @NotNull Instant deletedAt) {
        try (
                Connection connection = SQLDataSource.getConnection();
                PreparedStatement update = connection.prepareStatement(
                        "UPDATE messages SET deleted_at = ? WHERE id = ? AND deleted_at IS NULL")
        ) {
            update.setObject(1, LocalDateTime.ofInstant(deletedAt, ZoneOffset.UTC));
            update.setLong(2, messageId);
            update.executeUpdate();
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
    }

    /** 여러 메시지의 삭제 시각을 한 번에 기록합니다. (일괄 삭제) */
    public static void markDeleted(@NotNull Collection<Long> messageIds, @NotNull Instant deletedAt) {
        if (messageIds.isEmpty()) return;
        String placeholders = String.join(",", Collections.nCopies(messageIds.size(), "?"));
        try (
                Connection connection = SQLDataSource.getConnection();
                PreparedStatement update = connection.prepareStatement(
                        "UPDATE messages SET deleted_at = ? WHERE deleted_at IS NULL AND id IN (" + placeholders + ")")
        ) {
            update.setObject(1, LocalDateTime.ofInstant(deletedAt, ZoneOffset.UTC));
            int i = 2;
            for (long id : messageIds) {
                update.setLong(i++, id);
            }
            update.executeUpdate();
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
    }

    /**
     * 채널이 삭제되면 그 안의 메시지에 대한 삭제 이벤트가 오지 않으므로, 채널 단위로 삭제를 기록합니다.
     *
     * @return 삭제로 기록된 메시지 수
     */
    public static int markChannelDeleted(long channelId, @NotNull Instant deletedAt) {
        try (
                Connection connection = SQLDataSource.getConnection();
                PreparedStatement update = connection.prepareStatement(
                        "UPDATE messages SET deleted_at = ? WHERE channel_id = ? AND deleted_at IS NULL")
        ) {
            update.setObject(1, LocalDateTime.ofInstant(deletedAt, ZoneOffset.UTC));
            update.setLong(2, channelId);
            return update.executeUpdate();
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return 0;
    }

    /** 수정 이력을 오래된 순으로 가져옵니다. */
    public static @NotNull List<String> getRevisions(long messageId) {
        List<String> revisions = new ArrayList<>();
        try (
                Connection connection = SQLDataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(
                        "SELECT content FROM message_revisions WHERE message_id = ? ORDER BY revision")
        ) {
            select.setLong(1, messageId);
            try (ResultSet rs = select.executeQuery()) {
                while (rs.next()) {
                    revisions.add(rs.getString("content"));
                }
            }
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return revisions;
    }

    /** 수정 이력을 시각과 함께 오래된 순으로 가져옵니다. */
    public static @NotNull List<Revision> findRevisions(long messageId) {
        List<Revision> revisions = new ArrayList<>();
        try (
                Connection connection = SQLDataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(
                        "SELECT revision, content, replaced_at FROM message_revisions WHERE message_id = ? ORDER BY revision")
        ) {
            select.setLong(1, messageId);
            try (ResultSet rs = select.executeQuery()) {
                while (rs.next()) {
                    revisions.add(new Revision(rs.getInt("revision"), rs.getString("content"),
                            rs.getObject("replaced_at", LocalDateTime.class).toInstant(ZoneOffset.UTC)));
                }
            }
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return revisions;
    }

    /** 여러 메시지의 수정 이력을 메시지별로, 오래된 순으로 가져옵니다. */
    public static @NotNull Map<Long, List<String>> getRevisions(@NotNull Collection<Long> messageIds) {
        Map<Long, List<String>> result = new HashMap<>();
        if (messageIds.isEmpty()) return result;
        String placeholders = String.join(",", Collections.nCopies(messageIds.size(), "?"));
        try (
                Connection connection = SQLDataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(
                        "SELECT message_id, content FROM message_revisions WHERE message_id IN (" + placeholders + ") "
                                + "ORDER BY message_id, revision")
        ) {
            int i = 1;
            for (long id : messageIds) {
                select.setLong(i++, id);
            }
            try (ResultSet rs = select.executeQuery()) {
                while (rs.next()) {
                    result.computeIfAbsent(rs.getLong("message_id"), k -> new ArrayList<>()).add(rs.getString("content"));
                }
            }
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return result;
    }

    /**
     * {@code guild_id}가 비어 있는 이전 데이터를 채웁니다.
     * 봇이 볼 수 있는 채널만 채울 수 있으며, 삭제된 채널은 NULL로 남습니다.
     */
    public static void backfillGuildIds(@NotNull JDA jda) {
        try (Connection connection = SQLDataSource.getConnection()) {
            List<Long> channelIds = new ArrayList<>();
            try (PreparedStatement select = connection.prepareStatement(
                    "SELECT DISTINCT channel_id FROM messages WHERE guild_id IS NULL");
                 ResultSet rs = select.executeQuery()) {
                while (rs.next()) {
                    channelIds.add(rs.getLong(1));
                }
            }
            if (channelIds.isEmpty()) return;

            int resolved = 0;
            long rows = 0;
            try (PreparedStatement update = connection.prepareStatement(
                    "UPDATE messages SET guild_id = ? WHERE channel_id = ? AND guild_id IS NULL")) {
                for (long channelId : channelIds) {
                    GuildChannel channel = jda.getGuildChannelById(channelId);
                    if (channel == null) continue;
                    update.setLong(1, channel.getGuild().getIdLong());
                    update.setLong(2, channelId);
                    rows += update.executeUpdate();
                    resolved++;
                }
            }
            LOGGER.info("messages.guild_id 채우기: 채널 {}/{}개, {}행", resolved, channelIds.size(), rows);
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
    }

    private static LocalDateTime utc(OffsetDateTime time) {
        return LocalDateTime.ofInstant(time.toInstant(), ZoneOffset.UTC);
    }

    private static @Nullable Instant toInstant(@Nullable LocalDateTime time) {
        // DATETIME은 UTC로 저장되어 있으므로 JVM 기본 시간대로 해석하지 않습니다.
        return time == null ? null : time.toInstant(ZoneOffset.UTC);
    }
}
