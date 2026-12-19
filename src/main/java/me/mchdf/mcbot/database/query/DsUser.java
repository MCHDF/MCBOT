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
            while (rs.next()) {
                String id = rs.getString("id");
                UserData data = new UserData(id);
                data.setName(rs.getString("name"));
                data.setXP(rs.getInt("xp"));
                data.setLevel(rs.getInt("level"));
                if (hasCardTheme) {
                    data.setCard(CardTheme.fromKey(rs.getString("xp_card_theme")), rs.getInt("xp_card_accent"));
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
     * @return 저장했으면 true (DB 오류, 007 마이그레이션 전이면 false)
     */
    public static boolean saveCardTheme(String userId, CardTheme theme, int accent) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("UPDATE users SET xp_card_theme = ?, xp_card_accent = ? WHERE id = ?;")
        ) {
            statement.setString(1, theme.key);
            statement.setInt(2, theme.validAccent(accent));
            statement.setString(3, userId);
            return statement.executeUpdate() > 0;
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
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("DELETE FROM users WHERE id = ?;")
        ) {
            statement.setString(1, user.getId());
            statement.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
