package me.mchdf.mcbot.database.query;

import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.users.UserData;
import me.mchdf.mcbot.users.UserDataManager;
import me.mchdf.mcbot.xp.card.CardTheme;
import net.dv8tion.jda.api.entities.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;

public class DsUser {

    public static void initialize() {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("SELECT * FROM users;")
        ) {
            ResultSet rs = statement.executeQuery();
            // 007 마이그레이션 전의 DB에서도 유저를 불러올 수 있도록, 테마 컬럼은 있을 때만 읽는다.
            boolean hasCardTheme = hasColumn(rs, "xp_card_theme") && hasColumn(rs, "xp_card_accent");
            boolean hasCardBanner = hasColumn(rs, "xp_card_banner");
            while (rs.next()) {
                String id = rs.getString("id");
                UserData data = new UserData(id);
                data.setName(rs.getString("name"));
                data.setXP(rs.getInt("xp"));
                data.setLevel(rs.getInt("level"));
                if (hasCardTheme) {
                    data.setCard(CardTheme.fromKey(rs.getString("xp_card_theme")), rs.getInt("xp_card_accent"));
                }
                if (hasCardBanner) {
                    data.setCardBanner(rs.getBoolean("xp_card_banner"));
                }
                UserDataManager.getData().addUser(id, data);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private static boolean hasColumn(ResultSet rs, String name) throws SQLException {
        ResultSetMetaData meta = rs.getMetaData();
        for (int i = 1; i <= meta.getColumnCount(); i++) {
            if (name.equalsIgnoreCase(meta.getColumnLabel(i))) {
                return true;
            }
        }
        return false;
    }

    /**
     * XP 카드 테마를 저장한다. 고른 즉시 남도록 주기 저장과 따로 쓴다.
     *
     * @param banner 프로필 배너를 배경으로 쓸지
     * @return 전부 저장했으면 true. DB 오류, 007 마이그레이션 전,
     *         또는 008 마이그레이션 전에 배경 선택이 있는 테마를 저장한 경우(배경 선택이 빠짐)에는 false
     */
    public static boolean saveCardTheme(String userId, CardTheme theme, int accent, boolean banner) {
        try (final Connection connection = SQLDataSource.getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE users SET xp_card_theme = ?, xp_card_accent = ?, xp_card_banner = ? WHERE id = ?;")) {
                statement.setString(1, theme.key);
                statement.setInt(2, theme.validAccent(accent));
                statement.setBoolean(3, banner);
                statement.setString(4, userId);
                return statement.executeUpdate() > 0;
            } catch (SQLException e) {
                // 008 마이그레이션 전이면 xp_card_banner가 없다. 테마와 색만이라도 저장한다.
                e.printStackTrace();
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE users SET xp_card_theme = ?, xp_card_accent = ? WHERE id = ?;")) {
                statement.setString(1, theme.key);
                statement.setInt(2, theme.validAccent(accent));
                statement.setString(3, userId);
                // 배경 선택이 의미 없는 테마라면 빠진 것이 없으므로 저장된 것으로 본다.
                return statement.executeUpdate() > 0 && !theme.usesBanner;
            }
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    public static void initNewUser(User user) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("INSERT INTO users (id, name) VALUES (?,?);")
        ) {
            statement.setString(1, user.getId());
            statement.setString(2, user.getName());
            statement.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void removeUser(User user) {
        removeUser(user.getId());
    }

    /**
     * 유저와 그 유저의 날짜별 XP 기록을 DB에서 지운다.
     *
     * @return 지웠으면 (또는 이미 없으면) true, DB 오류면 false
     */
    public static boolean removeUser(String userId) {
        try (final Connection connection = SQLDataSource.getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement("DELETE FROM xp_daily WHERE user_id = ?;")) {
                statement.setString(1, userId);
                statement.executeUpdate();
            } catch (SQLException e) {
                // 007 마이그레이션 전이면 xp_daily가 없다(MySQL 1146). 그때만 유저만이라도 지운다.
                // 다른 오류에서 유저를 지우면 날짜별 기록만 남아 다시 정리할 수 없으므로 그만둔다.
                if (e.getErrorCode() != 1146) {
                    throw e;
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("DELETE FROM users WHERE id = ?;")) {
                statement.setString(1, userId);
                statement.executeUpdate();
            }
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }
}
