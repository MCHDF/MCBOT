package me.mchdf.mcbot.task;

import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.user.UserData;
import me.mchdf.mcbot.user.UserDataManager;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Timer;
import java.util.TimerTask;

public class UserDataSaveTask {

    private static final Logger LOGGER = LoggerFactory.getLogger(UserDataSaveTask.class);

    public void run() {
        Timer timer = new Timer(true);
        TimerTask timerTask = new TimerTask() {
            public void run() {
                UserDataManager manager = UserDataManager.getData();
                if (!manager.getUsers().isEmpty()) {
                    manager.getUsers().forEach(id -> {
                        UserData data = manager.getUserData(id);
                        try (
                            final Connection connection = SQLDataSource.getConnection();
                            PreparedStatement users = connection.prepareStatement("UPDATE users SET " +
                                    "name=?, " +
                                    "level=?, " +
                                    "xp=?, " +
                                    "money=?, " +
                                    "daily_next=? " +
                                    "WHERE id =?;");
                            PreparedStatement user_config = connection.prepareStatement("UPDATE user_config SET allow_xp=?, allow_economy=? WHERE id=?;");
                        ) {
                            users.setString(1, data.getName());
                            users.setInt(2, data.getLevel());
                            users.setInt(3, data.getXP());
                            users.setInt(4, data.getMoney());
                            users.setString(5, data.getNextDaily());
                            users.setString(6, data.getID());
                            users.executeUpdate();
                            user_config.setBoolean(1, data.isAllowedXP());
                            user_config.setBoolean(2, data.isAllowedEconomy());
                            user_config.setString(3, data.getID());
                            user_config.executeUpdate();
                            // SQLQuery.st.executeUpdate("UPDATE users SET name = '" + data.getName() + "', level = " + data.getLevel() + ", xp = " + data.getXP() + ", money = " + data.getMoney() + ", bank = " + data.getBank() + ", daily_next = '" + data.getNextDaily() + "' WHERE id = '" + data.getID() + "'");
                        } catch (SQLException e) {
                            e.printStackTrace();
                        }
                    });
                    LOGGER.debug("User Data has Backup!");
                }
            }
        };
        timer.schedule(timerTask, 0L, 60000L);
    }
}
