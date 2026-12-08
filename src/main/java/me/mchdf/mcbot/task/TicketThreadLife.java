package me.mchdf.mcbot.task;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.database.SQLDataSource;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.TimeUnit;

public class TicketThreadLife {

    private static final Logger LOGGER = LoggerFactory.getLogger(TicketThreadLife.class);

    public void run() {
        Timer timer = new Timer(true);
        TimerTask task = new TimerTask() {
            public void run() {
                try (
                        Connection connection = SQLDataSource.getConnection();
                        PreparedStatement statement = connection.prepareStatement("SELECT * FROM ticket_channel;")) {
                    ResultSet rs = statement.executeQuery();

                    while (rs.next()) {
                        ThreadChannel channel = Main.bot.getThreadChannelById(rs.getString("thread_id"));
                        if (channel != null) {
                            channel.getManager().setArchived(false).setLocked(false).queue();
                            LOGGER.debug("스레드 비아카이브 완료 (" + channel.getId() + ")");
                        } else {
                            LOGGER.debug("스레드 존재하지 않음 (" + rs.getString("thread_id") + ")");
                        }
                    }

                } catch (SQLException e) {
                    LOGGER.error("스레드 비아카이브 문제 발생");
                    throw new RuntimeException(e);
                }
            }
        };
        timer.schedule(task, TimeUnit.MILLISECONDS.convert(1, TimeUnit.DAYS));
    }

}
