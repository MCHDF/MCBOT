package me.mchdf.mcbot.query;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import me.mchdf.mcbot.database.SQLDataSource;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;

public class MCGuild {

    public static Member getMember(String messageId, Guild guild) {
        Member member = null;
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement("SELECT author FROM message WHERE id = '" + messageId + "';");
        ) {
            ResultSet rs = statement.executeQuery();
            rs.next();
            member = guild.getMemberById(rs.getString("author"));
            rs.close();

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return member;
    }
}
