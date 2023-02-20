package me.mchdf.mcbot.message;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.Date;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildManager;
import me.mchdf.mcbot.database.query.Attachments;
import me.mchdf.mcbot.database.query.Messages;
import me.mchdf.mcbot.database.query.Ticket;
import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class MessageReceived extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(MessageReceived.class);

    @Override
    public void onMessageReceived(MessageReceivedEvent event) {

        if (event.getAuthor().isBot() || event.isWebhookMessage() || !event.isFromGuild()) {
            return;
        }

        // ToDo
        /*
         * 최대 문자 사이즈 체크 (봇 기준 1024)
         * 스레드에서 이벤트 발생시, 텍스트 채널이 아닌 스레드 채널임을 인지하고 예외처리
         */

        long createdDate = event.getMessage().getTimeCreated().toEpochSecond();
        String message = event.getMessage().getContentDisplay();
        String message_id = event.getMessageId();
        String channel_id = event.getChannel().getId();
        String author_id = event.getAuthor().getId();
        String author_name = event.getAuthor().getAsTag();

        GuildData data = GuildManager.getData().getGuildData(event.getGuild());

        if (!data.isAllowedCollectMessage()) {
            return;
        }

        
        Date date = new Date();
        SimpleDateFormat format = new SimpleDateFormat("[HH:mm:ss.SSS]");
        String currDate = format.format(date);
        String channel = " [" + event.getGuild().getId() + "]";

        if (event.getChannelType().isThread()) {
            channel = channel + " [" + event.getChannel().asThreadChannel().getId() + "] [" + message_id + "] ";
        } else if (Ticket.isTicket(event.getChannel().getType().equals(ChannelType.TEXT) ? event.getChannel().asTextChannel() : null)) {
            channel = channel + " Ticket[" + channel_id + "] [" + message_id + "] ";
        } else {
            channel = channel + " [" + channel_id + "] [" + message_id + "] ";
        }

        if (event.getMessage().getContentDisplay().length() == Message.MAX_CONTENT_LENGTH) {
            LOGGER.info("메시지 내용이 너무 길어요! (1024자 이상)");
            if (event.getChannelType().isThread()) {
                channel = channel + " [" + event.getChannel().asThreadChannel().getId() + "] [" + message_id + "] ";
            } else if (Ticket.isTicket(event.getChannel().getType().equals(ChannelType.TEXT) ? event.getChannel().asTextChannel() : null)) {
                channel = channel + " Ticket[" + channel_id + "] [" + message_id + "] ";
            } else {
                channel = channel + " [" + channel_id + "] [" + message_id + "] ";
            }
            LOGGER.info(channel);
            return;
        }

        if (event.getGuild().getId().equals(Config.ZBC_GUILD_ID)) {
            SwearMessageFilter.onZBC(event, data, message);
        } else if (data.hasLogChannel() && data.hasFilterExceptionChannel()) {
            SwearMessageFilter.execute(event, data, message);
        }

        String logg;
        if (event.getMember().getNickname() == null) {
            logg = currDate + channel + author_name + ": ";
        } else {
            logg = currDate + channel + author_name + "(" + event.getMember().getNickname() + ")" + ": ";
        }

        if (!event.getMessage().getContentDisplay().isEmpty()) {
            System.out.println(logg + event.getMessage().getContentDisplay());
            Messages.cacheMessage(message, message_id, author_id, channel_id, createdDate);
        }
        
        if (!event.getMessage().getStickers().isEmpty()) {
            event.getMessage().getStickers().forEach(stic -> {
                Attachments.cacheSticker(stic, message_id, channel_id, stic.getTimeCreated().toEpochSecond());
                System.out.println(logg + stic.getIconUrl());
            });
        }
        if (!event.getMessage().getAttachments().isEmpty()) {
            event.getMessage().getAttachments().forEach(attach -> {
                Messages.cacheMessage(attach.getFileName(), message_id, author_id, channel_id, createdDate);
                Attachments.cacheAttachment(attach, message_id, channel_id, attach.getTimeCreated().toEpochSecond());
                String dir = "/home/mchdf/discord/" + event.getGuild().getId() + "/" + event.getChannel().getId() + "/" + event.getMessageId() + "/";
                try {
                    Files.createDirectories(Path.of(dir));
                    File file = attach.getProxy().downloadToFile(new File(dir + attach.getFileName())).get();

                    if (file.length() > Main.bot.getSelfUser().getAllowedFileSize()) {
                        System.out.println(logg + "파일 용량이 너무 커요!");
                    } else {
                        System.out.println(logg + attach.getFileName());
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
        }

        if (!event.getMessage().getEmbeds().isEmpty()) {
            event.getMessage().getEmbeds().forEach(messageEmbed -> {
                // 임베드 메시지는 봇이나 시스템 혹은 웹훅같은 일반 유저가 보낼 수 없는 메시지로 간주하고 캐싱을 진행하지 않음
                System.out.println(logg + "(임베드 메시지에요! 자세한 정보는 " + messageEmbed.getUrl() + " )");
            });
        }
    }
}
