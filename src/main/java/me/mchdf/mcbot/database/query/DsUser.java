package me.mchdf.mcbot.database.query;

import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.users.UserData;
import me.mchdf.mcbot.users.UserDataManager;
import net.dv8tion.jda.api.entities.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class DsUser {

    public static void initialize() {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("SELECT * FROM users;")
        ) {
            ResultSet rs = statement.executeQuery();
            while (rs.next()) {
                String id = rs.getString("id");
                UserData data = new UserData(id);
                data.setName(rs.getString("name"));
                data.setXP(rs.getInt("xp"));
                data.setLevel(rs.getInt("level"));
                UserDataManager.getData().addUser(id, data);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void initNewUser(User user) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("INSERT INTO users VALUES (?,?,1,0);")
        ) {
            statement.setString(1, user.getId());
            statement.setString(2, user.getName());
            statement.executeQuery();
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
            statement.executeQuery();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
