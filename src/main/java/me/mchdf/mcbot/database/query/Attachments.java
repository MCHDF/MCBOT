package me.mchdf.mcbot.database.query;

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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Attachments {

    private static final Logger LOGGER = LoggerFactory.getLogger(Attachments.class);

    public static List<String> getAttachments(String messageId) throws SQLException {
        LOGGER.debug("첨부파일 정보 가져오는 중...");
        List<String> attachList = new ArrayList<>();
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement getter = connection.prepareStatement("SELECT name FROM attachments WHERE id = ?;")
        ) {
            getter.setString(1, messageId);
            try (ResultSet rs = getter.executeQuery()) {
                while (rs.next()) {
                    attachList.add(rs.getString("name"));
                }
            }
            LOGGER.debug("첨부파일 정보 가져오기 완료.");
            return attachList;
        }
    }

    public static void deleteAttachmentsCache(String messageId) {
        LOGGER.debug("첨부파일 캐시 삭제 중...");
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement deletter = connection.prepareStatement("DELETE FROM attachments WHERE id = ?")
        ) {
            deletter.setString(1, messageId);
            deletter.execute();
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
    }

    public static void cacheAttachment(Message.Attachment attachment, String message_Id, String channel_id, String author_id, long date) {
        LOGGER.debug("첨부파일 캐싱 중...");
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement insert = connection.prepareStatement("INSERT INTO attachments(id, author, channel, attachId, name, date) VALUES(?,?,?,?,?,?);")
        ) {
            
            insert.setString(1, message_Id);
            insert.setString(2, author_id);
            insert.setString(3, channel_id);
            insert.setLong(4, attachment.getIdLong());
            insert.setString(5, attachment.getFileName());
            insert.setLong(6, date);
            insert.executeUpdate();
            LOGGER.debug("첨부파일 캐싱 완료");
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
    }

    public static void cacheSticker(Sticker sticker, String message_Id, String channel_id, String author_id, long date) {
        System.out.println(sticker.getIconUrl());
        long stickerId = sticker.getIdLong();
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement insert = connection.prepareStatement("INSERT INTO attachments(id, author, channel, attachId, name, date) VALUES(?,?,?,?,?,?);")
        ) {
            insert.setString(1, message_Id);
            insert.setString(2, author_id);
            insert.setString(3, channel_id);
            insert.setLong(4, stickerId);
            insert.setString(5, sticker.getIconUrl());
            insert.setLong(6, date);
            insert.executeUpdate();
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
    }
}
