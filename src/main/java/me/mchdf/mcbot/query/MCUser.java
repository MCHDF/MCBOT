package me.mchdf.mcbot.query;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import me.mchdf.mcbot.user.UserData;
import me.mchdf.mcbot.user.UserDataManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.database.SQLQuery;
import net.dv8tion.jda.api.entities.User;

public class MCUser {

    private static final Logger LOGGER = LoggerFactory.getLogger(MCUser.class);

    public static void saveData(User user) {
        UserData data = UserDataManager.getData().getUserData(user);
        if (data == null) {
            LOGGER.info("유저 데이터 저장 도중 문제가 발생하였습니다. (NULL)");
        }

        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement info = connection.prepareStatement("INSERT IGNORE mcbot.users VALUES (?,?,?,?,?,null);");
            PreparedStatement config = connection.prepareStatement("INSERT IGNORE user_config VALUES (?,?,?);");
        ) {
            info.setString(1, data.getID());
            info.setString(2, data.getName());
            info.setInt(3, data.getLevel());
            info.setInt(4, data.getXP());
            info.setInt(5, data.getMoney());
            
            config.setString(1, data.getID());
            config.setBoolean(2, data.isAllowedXP());
            config.setBoolean(3, data.isAllowedEconomy());

            info.executeUpdate();

            config.executeUpdate();

        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
    }

    public static User getUserFromMessageId(String messageId) {
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement query = connection.prepareStatement("SELECT author FROM message WHERE id = ?;");
        ) {
            LOGGER.debug(messageId);
            query.setString(1, messageId);
            LOGGER.debug(query.toString());
            ResultSet rs = query.executeQuery();
            if (rs.next()) {
                LOGGER.debug(rs.getString("author"));
                return Main.bot.retrieveUserById(rs.getString("author")).complete();
            }
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return null;
    }

    public static boolean isBot(long messageId) {
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement find = connection.prepareStatement("SELECT author FROM message WHERE id = ?;");
        ) {
            find.setLong(1, messageId);
            ResultSet rs = find.executeQuery();
            if (rs.next()) {
                return Main.bot.retrieveUserById(rs.getLong("author")).complete().isBot();
            }
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return false;
    }
}
