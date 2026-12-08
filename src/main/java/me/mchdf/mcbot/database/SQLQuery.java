package me.mchdf.mcbot.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import me.mchdf.mcbot.utils.Alert;
import me.mchdf.mcbot.Main;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SQLQuery {

    private static final Logger LOGGER = LoggerFactory.getLogger(SQLQuery.class);

    public static void printQueryERROR(SQLException e) {
        LOGGER.warn(Alert.ERROR_SQL_QUERY);
        e.printStackTrace();
    }

    /*
    *
    * 신고 티켓
    *
    * */
    public static boolean isReportChannel(TextChannel channel) {
        boolean yes = false;
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement("SELECT channel_id from report WHERE channel_id = ?;")
        ) {
            statement.setString(1, channel.getId());
            ResultSet rs = statement.executeQuery();
            yes = rs.next();
            rs.close();
        } catch (SQLException e) {
            printQueryERROR(e);
        }
        return yes;
    }

    public static void createReportChannel(TextChannel channel, User user, String date, String thread_id) {
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO report VALUES(?,?,?,?);"
            )
        ) {
            statement.setString(1, channel.getId());
            statement.setString(2, user.getId());
            statement.setString(3, date);
            statement.setString(4, thread_id);
            statement.executeUpdate();
        } catch (SQLException e) {
            printQueryERROR(e);
        }
    }

    public static boolean alreadyReportChannel(User user) {
        boolean yes = false;
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement("SELECT user_id FROM report WHERE user_id = ?;")
        ) {
            statement.setString(1, user.getId());
            ResultSet rs = statement.executeQuery();
            yes = rs.next();
            rs.close();

        } catch (SQLException e) {
            printQueryERROR(e);
        }
        return yes;
    }

    public static String getReportAuthorByChannelId(TextChannel channel) {
        String chID = channel.getId();
        String author_id = null;
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement("SELECT user_id FROM report WHERE channel_id = ?;")
        ) {
            statement.setString(1, chID);
            ResultSet rs = statement.executeQuery();
            if (rs.next()) {
                author_id = rs.getString("user_id");
            }
            rs.close();

        } catch (SQLException e) {
            printQueryERROR(e);
        }
        return author_id;
    }

    public static long getReportCreatedAt(TextChannel channel) {
        String chID = channel.getId();
        long createAt = 0;
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement("SELECT createAt FROM report WHERE channel_id = ?;")
        ) {
            statement.setString(1, chID);
            ResultSet rs = statement.executeQuery();
            if (rs.next()) {
                createAt = rs.getLong("date");
            }
            rs.close();

        } catch (SQLException e) {
            printQueryERROR(e);
        }
        return createAt;
    }

    public static void deleteReportChannel(TextChannel channel) {
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement st1 = connection.prepareStatement("DELETE FROM report WHERE channel_id = ?;");
            PreparedStatement st2 = connection.prepareStatement("DELETE FROM ticket_thread WHERE channel_id = ?;")
        ) {
            st1.setString(1, channel.getId());
            st2.setString(1, channel.getId());
            st1.executeUpdate();
            st2.executeUpdate();
        } catch (SQLException e) {
            printQueryERROR(e);
        }
    }

    public static boolean hasReportChannelById(String channel_id) {
        boolean chID = false;
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement("SELECT channel_id FROM report WHERE channel_id = ?;")
        ) {
            statement.setString(1, channel_id);
            ResultSet rs = statement.executeQuery();
            chID = rs.next();
            rs.close();

        } catch (SQLException e) {
            printQueryERROR(e);
        }
        return chID;
    }

    public static ThreadChannel getReportThreadChannel(String channel_id) {
        ThreadChannel threadChannel = null;
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement("SELECT thread_id FROM report WHERE channel_id = ?;")
        ) {
            statement.setString(1, channel_id);
            ResultSet rs = statement.executeQuery();
            if (rs.next()) {
                threadChannel = Main.bot.getThreadChannelById(rs.getString("thread_id"));
            }
            rs.close();

        } catch (SQLException e) {
            printQueryERROR(e);
        }
        return threadChannel;
    }
}
