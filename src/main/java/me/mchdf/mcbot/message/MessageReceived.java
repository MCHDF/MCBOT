package me.mchdf.mcbot.message;

import java.awt.*;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.NoSuchAlgorithmException;
import java.text.SimpleDateFormat;
import java.util.Date;

import me.mchdf.mcbot.database.query.DsUser;
import me.mchdf.mcbot.users.UserData;
import me.mchdf.mcbot.users.UserDataManager;
import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import me.mchdf.mcbot.database.query.Attachments;
import me.mchdf.mcbot.database.query.Messages;
import me.mchdf.mcbot.database.query.Ticket;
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

        long createdDate = event.getMessage().getTimeCreated().toEpochSecond();
        String message = event.getMessage().getContentDisplay();
        String message_id = event.getMessageId();
        String channel_id = event.getChannel().getId();
        String author_id = event.getAuthor().getId();
        String author_name = event.getAuthor().getAsTag();

        GuildData data = GuildDataManager.getData().fromGuild(event.getGuild());

        if (!data.isAllowedCollectMessage()) {
            return;
        }

        if (!UserDataManager.getData().contains(author_id)) {
            UserDataManager.getData().addUser(event.getAuthor());
            DsUser.initNewUser(event.getAuthor());
        }

        if (UserDataManager.getData().contains(author_id)) {
            UserData userData = UserDataManager.getData().fromUser(author_id);
            try {
                userData.addXP();
                if ((userData.getLevel() * 300) <= userData.getXP()) {
                    userData.setXP(userData.getXP() - (userData.getLevel() * 300));
                    userData.addLevel();
                }
            } catch (NoSuchAlgorithmException e) {
                throw new RuntimeException(e);
            }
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
            LOGGER.info("메시지 내용이 너무 길어요! (2000자 이상)");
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
            // 카운터온라인 한정 스팸 필터링
            SwearMessageFilter.executeZBC(event, data, message);
        }

        String logg;
        if (event.getMember().getNickname() == null) {
            logg = currDate + channel + author_name + "||" + event.getMember().getId() + ": ";
        } else {
            logg = currDate + channel + author_name + "||" + event.getMember().getNickname() + "||" + event.getMember().getId() + ": ";
        }

        if (!event.getMessage().getContentDisplay().isEmpty()) {
            System.out.println(logg + event.getMessage().getContentDisplay());
            Messages.cacheMessage(message, message_id, author_id, channel_id, createdDate);
        }

        if (!event.getMessage().getStickers().isEmpty()) {
            event.getMessage().getStickers().forEach(stic -> {
                Attachments.cacheSticker(stic, author_id, message_id, channel_id, stic.getTimeCreated().toEpochSecond());
                System.out.println(logg + stic.getIconUrl());
            });
        }
        if (!event.getMessage().getAttachments().isEmpty()) {
            event.getMessage().getAttachments().forEach(attach -> {
                Attachments.cacheAttachment(attach, message_id, channel_id, author_id, attach.getTimeCreated().toEpochSecond());
                String dir = "/home/mchdf/discord/" + event.getGuild().getId() + "/" + event.getChannel().getId() + "/" + event.getMessageId() + "/";
                try {
                    Files.createDirectories(Path.of(dir));
                    File file = attach.getProxy().downloadToFile(new File(dir + attach.getFileName())).get();
                    System.out.println(logg + file.getName());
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
