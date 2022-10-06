package me.mchdf.mcbot.report;

import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.database.SQLQuery;
import me.mchdf.mcbot.query.Ticket;
import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.events.message.MessageUpdateEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class ReportMessageUpdate extends ListenerAdapter {

    @Override
    public void onMessageUpdate(MessageUpdateEvent event) {

        if (event.getAuthor().isBot() || event.getMessage().isWebhookMessage()) {
            return;
        }

        if (!event.getGuild().getId().equals(Config.ZBC_GUILD_ID)) {
            return;
        }

        if (!Ticket.isTicket(event.getChannel().asTextChannel())) {
            return;
        }

        ThreadChannel threadChannel = SQLQuery.getReportThreadChannel(event.getChannel().asTextChannel().getId());

        String updatedMessage = "**" + event.getAuthor().getName() + "**: " + event.getMessage().getContentDisplay();
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement("SELECT thread_message from ticket_thread WHERE ticket_message = '" + event.getMessageId() + "';");
        ) {
            ResultSet rs = statement.executeQuery();
            if (rs.next()) {
                threadChannel.editMessageById(rs.getString("thread_message"), updatedMessage).queue();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}