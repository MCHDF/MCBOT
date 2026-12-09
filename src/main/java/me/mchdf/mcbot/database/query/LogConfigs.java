package me.mchdf.mcbot.database.query;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.log.LogCategory;
import me.mchdf.mcbot.log.LogConfig;
import me.mchdf.mcbot.log.LogConfig.CategorySettings;
import me.mchdf.mcbot.log.LogEvent;

/**
 * 로그 설정 저장소 ({@code guild_log_settings}, {@code guild_log_categories}, {@code guild_log_excluded_channels}).
 * <p>
 * 저장은 길드 설정 전체를 한 트랜잭션으로 덮어씁니다.
 */
public final class LogConfigs {

    private static final Logger LOGGER = LoggerFactory.getLogger(LogConfigs.class);

    private LogConfigs() {
    }

    /** 전체 설정을 불러옵니다. (길드 ID -> 설정) */
    public static Map<Long, LogConfig> loadAll() {
        Map<Long, Long> defaults = new HashMap<>();
        Map<Long, Map<LogCategory, CategorySettings>> categories = new HashMap<>();
        Map<Long, Map<LogCategory, Set<Long>>> excluded = new HashMap<>();

        try (Connection connection = SQLDataSource.getConnection()) {
            try (PreparedStatement select = connection.prepareStatement(
                    "SELECT guild_id, default_channel_id FROM guild_log_settings");
                 ResultSet rs = select.executeQuery()) {
                while (rs.next()) {
                    defaults.put(rs.getLong("guild_id"), nullableLong(rs, "default_channel_id"));
                }
            }
            try (PreparedStatement select = connection.prepareStatement(
                    "SELECT guild_id, category, channel_id FROM guild_log_excluded_channels");
                 ResultSet rs = select.executeQuery()) {
                while (rs.next()) {
                    LogCategory category = LogCategory.fromKey(rs.getString("category"));
                    if (category == null) continue;
                    excluded.computeIfAbsent(rs.getLong("guild_id"), id -> new EnumMap<>(LogCategory.class))
                            .computeIfAbsent(category, c -> new LinkedHashSet<>())
                            .add(rs.getLong("channel_id"));
                }
            }
            try (PreparedStatement select = connection.prepareStatement(
                    "SELECT guild_id, category, enabled, channel_id, events, ignore_bots FROM guild_log_categories");
                 ResultSet rs = select.executeQuery()) {
                while (rs.next()) {
                    long guildId = rs.getLong("guild_id");
                    LogCategory category = LogCategory.fromKey(rs.getString("category"));
                    if (category == null) {
                        LOGGER.warn("알 수 없는 로그 카테고리 '{}' (guild {})", rs.getString("category"), guildId);
                        continue;
                    }
                    Set<Long> skip = excluded.getOrDefault(guildId, Map.of()).getOrDefault(category, Set.of());
                    categories.computeIfAbsent(guildId, id -> new EnumMap<>(LogCategory.class))
                            .put(category, new CategorySettings(
                                    rs.getBoolean("enabled"),
                                    nullableLong(rs, "channel_id"),
                                    parseEvents(category, rs.getString("events")),
                                    skip,
                                    rs.getBoolean("ignore_bots") || !category.botsToggleable));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("로그 설정을 불러오지 못함", e);
            return Map.of();
        }

        Map<Long, LogConfig> result = new HashMap<>();
        Set<Long> guilds = new LinkedHashSet<>(defaults.keySet());
        guilds.addAll(categories.keySet());
        for (long guildId : guilds) {
            result.put(guildId, new LogConfig(defaults.get(guildId), categories.getOrDefault(guildId, Map.of())));
        }
        return result;
    }

    /**
     * 길드의 로그 설정 전체를 저장합니다. 성공하면 true.
     *
     * @param updatedBy 저장한 사용자, 자동 정리면 null
     */
    public static boolean save(long guildId, LogConfig config, @Nullable Long updatedBy) {
        try (Connection connection = SQLDataSource.getConnection()) {
            boolean autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try (
                    PreparedStatement settings = connection.prepareStatement(
                            "INSERT INTO guild_log_settings (guild_id, default_channel_id, updated_at, updated_by) VALUES (?,?,?,?) "
                                    + "ON DUPLICATE KEY UPDATE default_channel_id = VALUES(default_channel_id), "
                                    + "updated_at = VALUES(updated_at), updated_by = VALUES(updated_by)");
                    PreparedStatement deleteCategories = connection.prepareStatement(
                            "DELETE FROM guild_log_categories WHERE guild_id = ?");
                    PreparedStatement insertCategory = connection.prepareStatement(
                            "INSERT INTO guild_log_categories (guild_id, category, enabled, channel_id, events, ignore_bots) VALUES (?,?,?,?,?,?)");
                    PreparedStatement deleteExcluded = connection.prepareStatement(
                            "DELETE FROM guild_log_excluded_channels WHERE guild_id = ?");
                    PreparedStatement insertExcluded = connection.prepareStatement(
                            "INSERT INTO guild_log_excluded_channels (guild_id, category, channel_id) VALUES (?,?,?)")
            ) {
                settings.setLong(1, guildId);
                setNullableLong(settings, 2, config.defaultChannelId());
                settings.setTimestamp(3, Timestamp.valueOf(Instant.now().atOffset(ZoneOffset.UTC).toLocalDateTime()));
                setNullableLong(settings, 4, updatedBy);
                settings.executeUpdate();

                deleteCategories.setLong(1, guildId);
                deleteCategories.executeUpdate();
                deleteExcluded.setLong(1, guildId);
                deleteExcluded.executeUpdate();

                for (LogCategory category : LogCategory.values()) {
                    CategorySettings s = config.get(category);
                    insertCategory.setLong(1, guildId);
                    insertCategory.setString(2, category.key);
                    insertCategory.setBoolean(3, s.enabled());
                    setNullableLong(insertCategory, 4, s.channelId());
                    insertCategory.setString(5, formatEvents(s.events()));
                    insertCategory.setBoolean(6, s.ignoreBots());
                    insertCategory.addBatch();

                    for (long channelId : s.excludedChannels()) {
                        insertExcluded.setLong(1, guildId);
                        insertExcluded.setString(2, category.key);
                        insertExcluded.setLong(3, channelId);
                        insertExcluded.addBatch();
                    }
                }
                insertCategory.executeBatch();
                insertExcluded.executeBatch();
                connection.commit();
                return true;
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(autoCommit);
            }
        } catch (SQLException e) {
            LOGGER.error("로그 설정 저장 실패 (guild {})", guildId, e);
            return false;
        }
    }

    /** 길드의 로그 설정을 모두 지웁니다. (봇이 길드에서 나갈 때) */
    public static void removeGuild(long guildId) {
        try (
                Connection connection = SQLDataSource.getConnection();
                PreparedStatement settings = connection.prepareStatement("DELETE FROM guild_log_settings WHERE guild_id = ?");
                PreparedStatement categories = connection.prepareStatement("DELETE FROM guild_log_categories WHERE guild_id = ?");
                PreparedStatement excluded = connection.prepareStatement("DELETE FROM guild_log_excluded_channels WHERE guild_id = ?")
        ) {
            for (PreparedStatement statement : new PreparedStatement[]{settings, categories, excluded}) {
                statement.setLong(1, guildId);
                statement.executeUpdate();
            }
        } catch (SQLException e) {
            LOGGER.error("길드 로그 설정 삭제 실패 (guild {})", guildId, e);
        }
    }

    // ------------------------------------------------------------------ helpers

    /** 쉼표로 구분한 이벤트 키를 읽습니다. 다른 카테고리의 이벤트나 알 수 없는 키는 무시합니다. */
    static Set<LogEvent> parseEvents(LogCategory category, @Nullable String value) {
        Set<LogEvent> events = EnumSet.noneOf(LogEvent.class);
        if (value == null || value.isBlank()) {
            return events;
        }
        Arrays.stream(value.split(","))
                .map(String::strip)
                .map(LogEvent::fromKey)
                .filter(Objects::nonNull)
                .filter(event -> event.category == category)
                .forEach(events::add);
        return events;
    }

    static String formatEvents(Set<LogEvent> events) {
        return events.stream().map(event -> event.key).collect(Collectors.joining(","));
    }

    private static @Nullable Long nullableLong(ResultSet rs, String column) throws SQLException {
        long value = rs.getLong(column);
        return rs.wasNull() ? null : value;
    }

    private static void setNullableLong(PreparedStatement statement, int index, @Nullable Long value) throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.BIGINT);
        } else {
            statement.setLong(index, value);
        }
    }
}
