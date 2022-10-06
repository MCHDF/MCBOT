package me.mchdf.mcbot.user;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import me.mchdf.mcbot.database.SQLDataSource;
import net.dv8tion.jda.api.entities.User;

public class UserDataManager {

    private static UserDataManager userDataManager = null;
    private final HashMap<String, UserData> userMap;
    private final List<String> userList;

    private UserDataManager() {
        this.userMap = new HashMap<>();
        this.userList = new ArrayList<>();
    }

    public static UserDataManager getData() {
        if (userDataManager == null) {
            userDataManager = new UserDataManager();
        }
        return userDataManager;
    }

    public void addUser(User user, UserData userData) {
        this.userMap.put(user.getId(), userData);
        this.userList.add(user.getId());
    }

    public void addUser(String id, UserData userData) {
        this.userMap.put(id, userData);
        this.userList.add(id);
    }

    public UserData getUserData(User user) {
        return this.userMap.get(user.getId());
    }

    public UserData getUserData(String id) {
        return this.userMap.get(id);
    }

    public void removeUserData(User user) {
        this.userMap.remove(user.getId());
        this.userList.remove(user.getId());
    }

    public void removeUserData(String id) {
        this.userMap.remove(id);
        this.userList.remove(id);
    }

    public boolean contains(User user) {
        return this.userMap.containsKey(user.getId());
    }

    public boolean contains(String id) {
        return this.userMap.containsKey(id);
    }

    public List<String> getUsers() {
        return this.userList;
    }

    public void updateUserData(UserData data) {
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement(
                "UPDATE users SET " + "`name` = '" + data.getName().replace("'", "\\'").replace("\"", "\\\"")
                + "', " + "level = " + data.getLevel() + "," + "xp = " + data.getXP() + "," + "money = "
                + data.getMoney() + "," + "daily_next = '"
                + data.getNextDaily() + "' " + "WHERE id = '" + data.getID() + "'"
            );
        ) {
            statement.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
