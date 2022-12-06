package me.mchdf.mcbot.ticket;

import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.query.Ticket;
import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.events.message.MessageUpdateEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import org.jetbrains.annotations.NotNull;

public class TicketMessageUpdate extends ListenerAdapter {

    @Override
    public void onMessageUpdate(@NotNull MessageUpdateEvent event) {

        if (event.getAuthor().isBot() || event.getMessage().isWebhookMessage() || !event.isFromType(ChannelType.TEXT)) {
            return;
        }

        if (!event.getGuild().getId().equals(Config.ZBC_GUILD_ID)) {
            return;
        }

        if (!Ticket.isTicket(event.getChannel().asTextChannel())) {
            return;
        }

        ThreadChannel threadChannel = event.getGuild().getThreadChannelById(Ticket.getTickeThreadIdByChannelId(event.getChannel().getId()));
        threadChannel.getManager().setArchived(false).setLocked(false).queue();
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