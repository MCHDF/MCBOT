package me.mchdf.mcbot.ticket;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.query.Ticket;
import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.entities.Message.Attachment;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.utils.FileUpload;

import java.io.File;

import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TicketMessageReceived extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(TicketMessageReceived.class);

    @Override
    public void onMessageReceived(@NotNull MessageReceivedEvent event) {
        if (event.getAuthor().isBot() || event.isWebhookMessage() || !event.isFromGuild() || event.isFromThread()) {
            return;
        }

        if (!event.getGuild().getId().equals(Config.ZBC_GUILD_ID)) {
            return;
        }

        if (!event.isFromType(ChannelType.TEXT)) {
            return;
        }

        TextChannel textChannel = event.getChannel().asTextChannel();

        if (Ticket.isTicket(textChannel) && Ticket.hasTicketThread(textChannel.getId())) {
            event.getGuild()
                    .getThreadChannelById(Ticket.getTickeThreadIdByChannelId(event.getChannel().getId()))
                    .getManager()
                    .setArchived(false)
                    .setLocked(false)
                    .queue();
            ThreadChannel threadChannel = event.getGuild().getThreadChannelById(Ticket.getTickeThreadIdByChannelId(event.getChannel().getId()));
            threadChannel.getManager().setArchived(false).setLocked(false).queue();

            String nickname;
            if (event.getMember().getNickname() != null) {
                nickname = event.getMember().getNickname();
            } else {
                nickname = event.getMember().getUser().getName();
            }

            Message thread = threadChannel.sendMessage("**" + nickname + "**: " + event.getMessage().getContentDisplay()).complete();

            Ticket.cacheTicketMessage(textChannel.getId(), threadChannel.getId(), event.getMessageId(), thread.getId());
            if (!event.getMessage().getAttachments().isEmpty()) {
                event.getMessage().getAttachments().forEach(attach -> {
                    Attachment attachment = attach;
                    String dir = "/home/mchdf/discord/ticket/" + event.getGuild().getId() + "/" + event.getChannel().getId() + "/" + event.getMessageId() + "/";
                    try {
                        File file = attachment.getProxy().downloadToFile(new File(dir + attachment.getFileName())).get();
                        if (file.length() > Main.bot.getSelfUser().getAllowedFileSize()) {
                            threadChannel.sendMessage("용량이 너무 커요! (최대 8MB)").queue();
                        } else {
                            threadChannel.sendFiles(FileUpload.fromData(file)).queue();
                        }

                        if (file.delete()) {
                            LOGGER.debug("티켓 디렉터리 삭제 완료");
                        } else {
                            LOGGER.debug("티켓 디렉터리 삭제 불가 (" + dir + ")");
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                });
            }
        }
    }

}
