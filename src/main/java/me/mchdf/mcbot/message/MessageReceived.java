package me.mchdf.mcbot.message;

import java.text.SimpleDateFormat;
import java.util.Date;

import me.mchdf.mcbot.database.query.DsUser;
import me.mchdf.mcbot.users.UserDataManager;
import me.mchdf.mcbot.xp.XPManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import me.mchdf.mcbot.database.query.Attachments;
import me.mchdf.mcbot.database.query.Messages;
import me.mchdf.mcbot.database.query.Ticket;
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

        String message = event.getMessage().getContentDisplay();
        String message_id = event.getMessageId();
        String channel_id = event.getChannel().getId();
        String author_id = event.getAuthor().getId();
        String author_name = event.getAuthor().getName();

        GuildData data = GuildDataManager.getData().fromGuild(event.getGuild());

        // 메시지 수집 동의 여부 (길드 데이터가 아직 없으면 수집하지 않음)
        if (data == null || !data.isAllowedCollectMessage()) {
            return;
        }

        if (!UserDataManager.getData().contains(author_id)) {
            UserDataManager.getData().addUser(event.getAuthor());
            DsUser.initNewUser(event.getAuthor());
        }

        XPManager.checkLevelUP(author_id);


        Date date = new Date();
        SimpleDateFormat format = new SimpleDateFormat("[HH:mm:ss.SSS]");
        String currDate = format.format(date);
        String channel = " [" + event.getGuild().getId() + "]";

        // 스레드, 티켓, 일반 채팅을 구분
        if (event.getChannelType().isThread()) {
            channel = channel + " [" + event.getChannel().asThreadChannel().getId() + "] [" + message_id + "] ";
        } else if (Ticket.isTicket(event.getChannel())) {
            channel = channel + " Ticket[" + channel_id + "] [" + message_id + "] ";
        } else {
            channel = channel + " [" + channel_id + "] [" + message_id + "] ";
        }

        String logg;
        if (event.getMember().getNickname() == null) {
            logg = currDate + channel + author_name + "||" + event.getMember().getId() + ": ";
        } else {
            logg = currDate + channel + author_name + "||" + event.getMember().getNickname() + "||" + event.getMember().getId() + ": ";
        }

        // 메시지 (첨부파일·스티커만 있는 메시지도 저장)
        Messages.save(event.getMessage());
        if (!message.isEmpty()) {
            System.out.println(logg + message);
        }

        // 첨부파일 · 스티커 (기록 후 비동기로 내려받음)
        Attachments.save(event.getMessage());
        event.getMessage().getStickers().forEach(sticker -> System.out.println(logg + "[스티커] " + sticker.getName()));
        event.getMessage().getAttachments().forEach(attach -> System.out.println(logg + "[첨부] " + attach.getFileName()));
    }
}
