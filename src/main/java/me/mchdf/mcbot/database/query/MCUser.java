package me.mchdf.mcbot.database.query;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.database.SQLQuery;
import net.dv8tion.jda.api.entities.User;

public class MCUser {

    private static final Logger LOGGER = LoggerFactory.getLogger(MCUser.class);

    public static User getUserFromMessageId(String messageId) {
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement query = connection.prepareStatement("SELECT author_id AS author FROM messages WHERE id = ?;")
        ) {
            LOGGER.debug(messageId);
            query.setLong(1, Long.parseLong(messageId));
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

    public static User getUserFromAttachment(String messageId) {
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement query = connection.prepareStatement("SELECT author FROM attachments WHERE id = ?;")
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
}
