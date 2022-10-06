package me.mchdf.mcbot.message;

import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.database.SQLQuery;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.sticker.Sticker;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class Attachments {

    public static List<String> getAttachments(String messageId) {
        List<String> attachList = new ArrayList<>();
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement getter = connection.prepareStatement("SELECT name FROM attachments WHERE id = ?;");
        ) {
            getter.setString(1, messageId);
            ResultSet rs = getter.executeQuery();
            while (rs.next()) {
                attachList.add(rs.getString("name"));
            }
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return attachList;
    }

    public static void cacheAttachment(Message.Attachment attachment, String message_Id, String channel_id) {
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement insert = connection.prepareStatement("INSERT INTO attachments(id, channel, attachId, name) VALUES(?,?,?,?);");
        ) {
            insert.setString(1, message_Id);
            insert.setString(2, channel_id);
            insert.setLong(3, attachment.getIdLong()); // attachmentId
            insert.setString(4, attachment.getFileName());
            insert.executeUpdate();
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
    }

    public static void cacheSticker(Sticker sticker, String message_Id, String channel_id) {
        System.out.println(sticker.getIconUrl());
        long stickerId = sticker.getIdLong();
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement insert = connection.prepareStatement("INSERT INTO attachments(id, channel, attachId, name) VALUES(?,?,?,?);");
        ) {
            insert.setString(1, message_Id);
            insert.setString(2, channel_id);
            insert.setLong(3, stickerId);
            insert.setString(4, sticker.getIconUrl());
            insert.executeUpdate();
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
    }
}
