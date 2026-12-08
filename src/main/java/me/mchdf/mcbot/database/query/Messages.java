package me.mchdf.mcbot.database.query;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.database.SQLQuery;

public class Messages {
    public static void cacheMessage(String message, String message_id, String author_id, String channel_id, long createdDate) {
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement("INSERT INTO message(author, channel, id, message, date) VALUES (?,?,?,?,?);")
        ) {
            statement.setString(1, author_id);
            statement.setString(2, channel_id);
            statement.setString(3, message_id);
            statement.setString(4, message);
            statement.setLong(5, createdDate);
            statement.executeUpdate();
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
    }

    public static String getMessage(String messageId) {
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement("SELECT message FROM message WHERE id = ?;")
        ) {
            statement.setString(1, messageId);
            ResultSet rs = statement.executeQuery();
            if(rs.next()) {
                return rs.getString("message");
            }
            rs.close();
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }

        return null;
    }

    public static boolean hasMessage(String messageId) {
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement("SELECT message FROM message WHERE id = ?;")
        ) {
            statement.setString(1, messageId);
            return statement.executeQuery().next();
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }

        return false;
    }

    public static void removeMessage(String messageId) {
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement delete = connection.prepareStatement("DELETE FROM message WHERE id = ?")
        ) {
            delete.setString(1, messageId);
            delete.execute();
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
    }

    public static void updateMessage(String message_id, String updatedMessage, String date) {
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement update = connection.prepareStatement("UPDATE message SET message=?,updateDate=? WHERE id = ?;")
        ) {
            String message = getMessage(message_id);
            if (message == null || message.isEmpty()) return; // 메시지가 없으면 오류로 간주해도 되지만, MCBOT이 가동되기 이전에 작성된 메시지가 수정된다면?
            
            update.setString(1, updatedMessage);
            update.setString(2, date);
            update.setString(3, message_id);
            update.execute();
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
    }
}
