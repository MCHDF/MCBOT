package me.mchdf.mcbot.report;

import me.mchdf.mcbot.database.SQLQuery;
import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.entities.sticker.Sticker;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class ReportMessageReceived extends ListenerAdapter {

    @Override
    public void onMessageReceived(MessageReceivedEvent event) {
        if (event.getAuthor().isBot() || event.isWebhookMessage() || !event.isFromGuild() || event.isFromThread()) {
            return;
        }

        if (!event.getGuild().getId().equals(Config.ZBC_GUILD_ID)) {
            return;
        }

        if (SQLQuery.hasReportChannelById(event.getChannel().asTextChannel().getId())) {
            ThreadChannel threadChannel = SQLQuery.getReportThreadChannel(event.getChannel().asTextChannel().getId());
            threadChannel
                    .sendMessage("**" + event.getAuthor().getName() + "**: " + event.getMessage().getContentDisplay())
                    .queue();
            if (!event.getMessage().getStickers().isEmpty()) {
                event.getMessage().getStickers().forEach(stic -> {
                    Sticker sticker = stic;
                    threadChannel.sendMessage(sticker.getIconUrl()).queue();
                });
            }
            if (!event.getMessage().getAttachments().isEmpty()) {
                event.getMessage().getAttachments().forEach(attach -> {
                    Message.Attachment attachment = attach;
                    threadChannel.sendMessage(attachment.getUrl()).queue();
                });
            }
        }
    }

}
