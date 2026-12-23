package me.mchdf.mcbot.database.query;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.dashboard.AccessGrants;
import me.mchdf.mcbot.database.SQLDataSource;

/**
 * 대시보드 접근 권한 저장소 ({@code guild_dashboard_access}).
 * <p>
 * 권한을 거두면 바로 막혀야 하므로 메모리에 두지 않고 요청마다 DB에서 읽습니다.
 */
public final class DashboardGrants {

    private static final Logger LOGGER = LoggerFactory.getLogger(DashboardGrants.class);
    private static final String ROLE = "ROLE";
    private static final String USER = "USER";

    private DashboardGrants() {
    }

    /** @return 읽지 못했으면 null. 허락한 사람이 없는 것(빈 값)과 구분해야 합니다. */
    public static @Nullable AccessGrants load(long guildId) {
        try (
                Connection connection = SQLDataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(
                        "SELECT guild_id, target_type, target_id FROM guild_dashboard_access WHERE guild_id = ?")
        ) {
            select.setLong(1, guildId);
            return read(select).getOrDefault(guildId, AccessGrants.NONE);
        } catch (SQLException e) {
            LOGGER.error("대시보드 접근 권한을 읽지 못함 (guild {})", guildId, e);
            return null;
        }
    }

    /** 허락한 사람이 있는 모든 길드 (길드 ID -> 권한). 읽지 못했으면 비어 있어, 소유자만 접근하게 됩니다. */
    public static Map<Long, AccessGrants> loadAll() {
        try (
                Connection connection = SQLDataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(
                        "SELECT guild_id, target_type, target_id FROM guild_dashboard_access")
        ) {
            return read(select);
        } catch (SQLException e) {
            LOGGER.error("대시보드 접근 권한을 읽지 못함", e);
            return Map.of();
        }
    }

    private static Map<Long, AccessGrants> read(PreparedStatement select) throws SQLException {
        Map<Long, Set<Long>> roles = new HashMap<>();
        Map<Long, Set<Long>> users = new HashMap<>();
        Set<Long> guilds = new HashSet<>();
        try (ResultSet rs = select.executeQuery()) {
            while (rs.next()) {
                long guildId = rs.getLong("guild_id");
                guilds.add(guildId);
                (ROLE.equals(rs.getString("target_type")) ? roles : users)
                        .computeIfAbsent(guildId, id -> new HashSet<>())
                        .add(rs.getLong("target_id"));
            }
        }
        Map<Long, AccessGrants> result = new HashMap<>();
        for (long guildId : guilds) {
            result.put(guildId, new AccessGrants(roles.getOrDefault(guildId, Set.of()), users.getOrDefault(guildId, Set.of())));
        }
        return result;
    }

    /**
     * 바뀐 것만 더하고 뺍니다. 그대로인 항목은 언제 누가 허락했는지가 남습니다.
     *
     * @return 저장했으면 true
     */
    public static boolean save(long guildId, AccessGrants before, AccessGrants after, long updatedBy) {
        try (Connection connection = SQLDataSource.getConnection()) {
            boolean autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try (
                    PreparedStatement delete = connection.prepareStatement(
                            "DELETE FROM guild_dashboard_access WHERE guild_id = ? AND target_type = ? AND target_id = ?");
                    PreparedStatement insert = connection.prepareStatement(
                            "INSERT INTO guild_dashboard_access (guild_id, target_type, target_id, created_at, created_by) VALUES (?,?,?,?,?) "
                                    + "ON DUPLICATE KEY UPDATE target_id = target_id")
            ) {
                LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
                change(delete, insert, guildId, ROLE, before.roleIds(), after.roleIds(), now, updatedBy);
                change(delete, insert, guildId, USER, before.userIds(), after.userIds(), now, updatedBy);
                connection.commit();
                return true;
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(autoCommit);
            }
        } catch (SQLException e) {
            LOGGER.error("대시보드 접근 권한 저장 실패 (guild {})", guildId, e);
            return false;
        }
    }

    private static void change(PreparedStatement delete, PreparedStatement insert, long guildId, String type,
                               Set<Long> before, Set<Long> after, LocalDateTime now, long updatedBy) throws SQLException {
        for (long id : before) {
            if (!after.contains(id)) {
                delete.setLong(1, guildId);
                delete.setString(2, type);
                delete.setLong(3, id);
                delete.executeUpdate();
            }
        }
        for (long id : after) {
            if (!before.contains(id)) {
                insert.setLong(1, guildId);
                insert.setString(2, type);
                insert.setLong(3, id);
                insert.setObject(4, now);
                insert.setLong(5, updatedBy);
                insert.executeUpdate();
            }
        }
    }

    /** 길드의 접근 권한을 모두 지웁니다. (봇이 길드에서 나갈 때) */
    public static void removeGuild(long guildId) {
        try (
                Connection connection = SQLDataSource.getConnection();
                PreparedStatement delete = connection.prepareStatement("DELETE FROM guild_dashboard_access WHERE guild_id = ?")
        ) {
            delete.setLong(1, guildId);
            delete.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("대시보드 접근 권한 삭제 실패 (guild {})", guildId, e);
        }
    }
}
