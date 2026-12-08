package me.mchdf.mcbot.task;

import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.users.UserData;
import me.mchdf.mcbot.users.UserDataManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.Timer;
import java.util.TimerTask;

public class SaveUserData {

    public void run() {
        Timer timer = new Timer(true);
        TimerTask timerTask = new TimerTask() {
            @Override
            public void run() {
                try {
                    UserDataManager.getData().getUserList().forEach(id -> {
                        UserData data = UserDataManager.getData().fromUser(id);
                        saveUserData(data);
                    });
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        };
        timer.schedule(timerTask, 1000L, 60000L);
    }

    public void saveUserData(UserData data) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("UPDATE users SET name=?, level=?, xp=? WHERE id=?")
        ) {
            statement.setString(1, data.getName());
            statement.setInt(2, data.getLevel());
            statement.setInt(3, data.getXP());
            statement.setString(4, data.getId());
            statement.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
