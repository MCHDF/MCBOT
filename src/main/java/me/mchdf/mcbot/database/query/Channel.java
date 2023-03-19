package me.mchdf.mcbot.database.query;

import me.mchdf.mcbot.database.SQLDataSource;

import java.sql.Connection;
import java.sql.PreparedStatement;

public class Channel {

    public static void channelDelete(String id) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("DELETE FROM message WHERE channel = ?;");
                PreparedStatement statement2 = connection.prepareStatement("DELETE FROM message WHERE channel = ?;")
                ) {
            statement.setString(1,id);
            statement.execute();
            statement2.setString(1, id);
            statement2.execute();
        } catch (Exception e) {

        }
    }
}
