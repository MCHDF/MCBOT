package me.mchdf.mcbot.database.query;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.ticket.TicketButton;
import me.mchdf.mcbot.ticket.TicketConfig;

/**
 * 서버별 티켓 설정 저장소 ({@code guild_ticket_settings}, {@code guild_ticket_buttons}, {@code guild_ticket_roles}).
 * <p>
 * 티켓을 열거나 설정 화면을 볼 때만 쓰므로 메모리에 두지 않고 그때마다 DB에서 읽습니다.
 */
public final class TicketConfigs {

    private static final Logger LOGGER = LoggerFactory.getLogger(TicketConfigs.class);
    private static final String CREATOR = "CREATOR";
    private static final String STAFF = "STAFF";
    private static final String MENTION = "MENTION";

    private TicketConfigs() {
    }

    /** @return 저장한 적이 없으면 {@link TicketConfig#defaults()}, 읽지 못했으면 null */
    public static @Nullable TicketConfig load(long guildId) {
        try (Connection connection = SQLDataSource.getConnection()) {
            return load(connection, guildId);
        } catch (SQLException e) {
            LOGGER.error("티켓 설정을 읽지 못함 (guild {})", guildId, e);
            return null;
        }
    }

    private static TicketConfig load(Connection connection, long guildId) throws SQLException {
        Set<Long> creators = new HashSet<>();
        Set<Long> staff = new HashSet<>();
        Map<Long, Set<Long>> mentions = new HashMap<>();
        try (PreparedStatement select = connection.prepareStatement(
                "SELECT kind, button_id, role_id FROM guild_ticket_roles WHERE guild_id = ?")) {
            select.setLong(1, guildId);
            try (ResultSet rs = select.executeQuery()) {
                while (rs.next()) {
                    long roleId = rs.getLong("role_id");
                    switch (rs.getString("kind")) {
                        case CREATOR -> creators.add(roleId);
                        case STAFF -> staff.add(roleId);
                        default -> mentions.computeIfAbsent(rs.getLong("button_id"), id -> new HashSet<>()).add(roleId);
                    }
                }
            }
        }

        List<TicketButton> buttons = new ArrayList<>();
        try (PreparedStatement select = connection.prepareStatement(
                "SELECT id, enabled, label, emoji, ticket_title, ticket_message, legacy_type FROM guild_ticket_buttons "
                        + "WHERE guild_id = ? ORDER BY position, id")) {
            select.setLong(1, guildId);
            try (ResultSet rs = select.executeQuery()) {
                while (rs.next()) {
                    long id = rs.getLong("id");
                    buttons.add(new TicketButton(id, rs.getBoolean("enabled"), rs.getString("label"), rs.getString("emoji"),
                            rs.getString("ticket_title"), rs.getString("ticket_message"),
                            mentions.getOrDefault(id, Set.of()), rs.getString("legacy_type")));
                }
            }
        }

        try (PreparedStatement select = connection.prepareStatement(
                "SELECT enabled, panel_title, panel_description, category_id, log_channel_id, panel_channel_id, panel_message_id "
                        + "FROM guild_ticket_settings WHERE guild_id = ?")) {
            select.setLong(1, guildId);
            try (ResultSet rs = select.executeQuery()) {
                if (!rs.next()) {
                    return TicketConfig.defaults();
                }
                Long panelChannel = nullableLong(rs, "panel_channel_id");
                Long panelMessage = nullableLong(rs, "panel_message_id");
                return new TicketConfig(rs.getBoolean("enabled"), rs.getString("panel_title"), rs.getString("panel_description"),
                        buttons, nullableLong(rs, "category_id"), nullableLong(rs, "log_channel_id"), creators, staff,
                        panelChannel == null || panelMessage == null ? null : new TicketConfig.Panel(panelChannel, panelMessage));
            }
        }
    }

    /**
     * 안내문을 올린 곳(panel)을 뺀 설정 전체를 저장합니다. 번호가 있는 버튼은 고치고, 없는 버튼은 새로 만들고, 빠진 버튼은 지웁니다.
     *
     * @return 새 버튼의 번호까지 채워진 저장 결과. 저장하지 못했으면 null
     */
    public static @Nullable TicketConfig save(long guildId, TicketConfig config, long updatedBy) {
        try (Connection connection = SQLDataSource.getConnection()) {
            boolean autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                // 설정 행을 먼저 써서 잠그므로, 같은 서버를 동시에 저장해도 한 번에 하나씩 처리된다.
                saveSettings(connection, guildId, config, updatedBy);
                List<TicketButton> buttons = saveButtons(connection, guildId, config.buttons());
                saveRoles(connection, guildId, config, buttons);
                TicketConfig saved = load(connection, guildId);
                connection.commit();
                return saved;
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(autoCommit);
            }
        } catch (SQLException e) {
            LOGGER.error("티켓 설정 저장 실패 (guild {})", guildId, e);
            return null;
        }
    }

    private static void saveSettings(Connection connection, long guildId, TicketConfig config, long updatedBy) throws SQLException {
        try (PreparedStatement upsert = connection.prepareStatement(
                "INSERT INTO guild_ticket_settings (guild_id, enabled, panel_title, panel_description, category_id, log_channel_id, updated_at, updated_by) "
                        + "VALUES (?,?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE enabled = VALUES(enabled), panel_title = VALUES(panel_title), "
                        + "panel_description = VALUES(panel_description), category_id = VALUES(category_id), "
                        + "log_channel_id = VALUES(log_channel_id), updated_at = VALUES(updated_at), updated_by = VALUES(updated_by)")) {
            upsert.setLong(1, guildId);
            upsert.setBoolean(2, config.enabled());
            upsert.setString(3, config.panelTitle());
            upsert.setString(4, config.panelDescription());
            setNullableLong(upsert, 5, config.categoryId());
            setNullableLong(upsert, 6, config.logChannelId());
            upsert.setObject(7, LocalDateTime.now(ZoneOffset.UTC));
            upsert.setLong(8, updatedBy);
            upsert.executeUpdate();
        }
    }

    private static List<TicketButton> saveButtons(Connection connection, long guildId, List<TicketButton> buttons) throws SQLException {
        Set<Long> removed = new HashSet<>();
        try (PreparedStatement select = connection.prepareStatement("SELECT id FROM guild_ticket_buttons WHERE guild_id = ?")) {
            select.setLong(1, guildId);
            try (ResultSet rs = select.executeQuery()) {
                while (rs.next()) {
                    removed.add(rs.getLong("id"));
                }
            }
        }
        List<TicketButton> saved = new ArrayList<>();
        try (
                PreparedStatement update = connection.prepareStatement(
                        "UPDATE guild_ticket_buttons SET position = ?, label = ?, emoji = ?, ticket_title = ?, ticket_message = ?, enabled = ? "
                                + "WHERE guild_id = ? AND id = ?");
                PreparedStatement insert = connection.prepareStatement(
                        "INSERT INTO guild_ticket_buttons (position, label, emoji, ticket_title, ticket_message, enabled, guild_id) VALUES (?,?,?,?,?,?,?)",
                        Statement.RETURN_GENERATED_KEYS);
                PreparedStatement delete = connection.prepareStatement("DELETE FROM guild_ticket_buttons WHERE guild_id = ? AND id = ?")
        ) {
            for (int position = 0; position < buttons.size(); position++) {
                TicketButton button = buttons.get(position);
                // 화면을 띄워 둔 사이 다른 사람이 지운 버튼이면 새로 만든다.
                boolean existing = removed.remove(button.id());
                PreparedStatement statement = existing ? update : insert;
                statement.setInt(1, position);
                statement.setString(2, button.label());
                statement.setString(3, button.emoji());
                statement.setString(4, button.ticketTitle());
                statement.setString(5, button.ticketMessage());
                statement.setBoolean(6, button.enabled());
                statement.setLong(7, guildId);
                if (existing) {
                    statement.setLong(8, button.id());
                    statement.executeUpdate();
                    saved.add(button);
                    continue;
                }
                statement.executeUpdate();
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("새 티켓 버튼의 번호를 받지 못함");
                    }
                    saved.add(button.withId(keys.getLong(1)));
                }
            }
            for (long id : removed) {
                delete.setLong(1, guildId);
                delete.setLong(2, id);
                delete.executeUpdate();
            }
        }
        return saved;
    }

    private static void saveRoles(Connection connection, long guildId, TicketConfig config, List<TicketButton> buttons) throws SQLException {
        try (
                PreparedStatement delete = connection.prepareStatement("DELETE FROM guild_ticket_roles WHERE guild_id = ?");
                PreparedStatement insert = connection.prepareStatement(
                        "INSERT INTO guild_ticket_roles (guild_id, kind, button_id, role_id) VALUES (?,?,?,?)")
        ) {
            delete.setLong(1, guildId);
            delete.executeUpdate();
            insertRoles(insert, guildId, CREATOR, 0, config.creatorRoleIds());
            insertRoles(insert, guildId, STAFF, 0, config.staffRoleIds());
            for (TicketButton button : buttons) {
                insertRoles(insert, guildId, MENTION, button.id(), button.mentionRoleIds());
            }
        }
    }

    private static void insertRoles(PreparedStatement insert, long guildId, String kind, long buttonId, Collection<Long> roleIds) throws SQLException {
        for (long roleId : roleIds) {
            insert.setLong(1, guildId);
            insert.setString(2, kind);
            insert.setLong(3, buttonId);
            insert.setLong(4, roleId);
            insert.executeUpdate();
        }
    }

    /**
     * 안내문을 올린 곳을 기록합니다. 설정을 한 번이라도 저장한 서버여야 합니다.
     *
     * @param panel 올린 안내문이 사라졌으면 null
     * @return 기록했으면 true
     */
    public static boolean savePanel(long guildId, @Nullable TicketConfig.Panel panel) {
        try (
                Connection connection = SQLDataSource.getConnection();
                PreparedStatement update = connection.prepareStatement(
                        "UPDATE guild_ticket_settings SET panel_channel_id = ?, panel_message_id = ? WHERE guild_id = ?")
        ) {
            setNullableLong(update, 1, panel == null ? null : panel.channelId());
            setNullableLong(update, 2, panel == null ? null : panel.messageId());
            update.setLong(3, guildId);
            return update.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.error("티켓 안내문 위치 저장 실패 (guild {})", guildId, e);
            return false;
        }
    }

    /** 봇이 길드에서 나갈 때 설정을 지웁니다. */
    public static void removeGuild(long guildId) {
        try (Connection connection = SQLDataSource.getConnection()) {
            for (String table : List.of("guild_ticket_roles", "guild_ticket_buttons", "guild_ticket_settings")) {
                try (PreparedStatement delete = connection.prepareStatement("DELETE FROM " + table + " WHERE guild_id = ?")) {
                    delete.setLong(1, guildId);
                    delete.executeUpdate();
                }
            }
        } catch (SQLException e) {
            LOGGER.error("티켓 설정 삭제 실패 (guild {})", guildId, e);
        }
    }

    static @Nullable Long nullableLong(ResultSet rs, String column) throws SQLException {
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
