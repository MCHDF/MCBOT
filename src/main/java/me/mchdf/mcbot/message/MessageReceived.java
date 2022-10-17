package me.mchdf.mcbot.message;

import java.awt.Color;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.Date;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildManager;
import me.mchdf.mcbot.query.Attachments;
import me.mchdf.mcbot.query.Messages;
import me.mchdf.mcbot.query.Ticket;
import me.mchdf.mcbot.user.UserData;
import me.mchdf.mcbot.user.UserDataManager;
import me.mchdf.mcbot.utils.Config;
import me.mchdf.mcbot.xp.XPManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class MessageReceived extends ListenerAdapter {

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

        if (event.getGuild().getId().equals(Config.ZBC_GUILD_ID)) {
            TextChannel channel = Main.bot.getTextChannelById("931551653998510100");
            if (data.getSwearList() != null && data.containSwearWord(message)) {
                MessageEmbed embed = new EmbedBuilder()
                        .setTitle("필터링됨")
                        .setThumbnail(event.getAuthor().getAvatarUrl())
                        .setDescription("사용할 수 없는 단어가 포함된 메시지를 발견하여 필터링 하였습니다.")
                        .setTimestamp(Instant.now())
                        .setColor(Color.RED)
                        .addField("[ 메시지 ]", "```" + message + "```", false)
                        .addField("[ 필터링된 단어 ]", "```" + data.getSwearWord(message) + "```", false)
                        .addField("[ 채널 ]", event.getChannel().getAsMention(), true)
                        .addField("[ 유저 ]", event.getAuthor().getAsMention(), true)
                        .build();
                channel.sendMessageEmbeds(embed).queue();
                event.getMessage().delete().queue();
            } else if (data.getSpamList() != null && data.containsSpamWords(message)) {
                MessageEmbed verify_cancel = new EmbedBuilder()
                        .setTitle("인증 권한 회수됨")
                        .setDescription("카운터온라인 서버에서 유저분의 계정이 해킹되었을 가능성을 염두하여 인증 권한을 회수하였습니다.\n"
                                + "계정에 문제가 없을을 확인하였다면, 카운터온라인 디스코드 서버에서 인증 갱신 서비스를 통하여 인증 역할을 다시 받으시기 바랍니다.")
                        .addField("[ 필터링된 메시지 ]", "```" + message + "```", false)
                        .setColor(Color.ORANGE)
                        .setThumbnail(Main.bot.getSelfUser().getAvatarUrl())
                        .setTimestamp(Instant.now())
                        .build();
                event.getAuthor().openPrivateChannel().flatMap(ch -> ch.sendMessageEmbeds(verify_cancel)).queue();
                MessageEmbed embed = new EmbedBuilder()
                        .setTitle("필터링됨")
                        .setThumbnail(event.getAuthor().getAvatarUrl())
                        .setDescription("스팸이 포함된 메시지를 발견하여, 필터링하고 인증 권환을 회수했습니다.")
                        .setTimestamp(Instant.now())
                        .setColor(Color.RED)
                        .addField("[ 메시지 ]", "```" + message + "```", false)
                        .addField("[ 필터링된 단어 ]", "```" + data.getSwearWord(message) + "```", false)
                        .addField("[ 채널 ]", event.getChannel().getAsMention(), true)
                        .addField("[ 유저 ]", event.getAuthor().getAsMention(), true)
                        .build();
                Role verify_role = event.getGuild().getRoleById("702154112808124440");
                event.getGuild().removeRoleFromMember(event.getMember(), verify_role).queue();
                channel.sendMessageEmbeds(embed).queue();
                event.getMessage().delete().queue();
            }
        } else if (data.hasLogChannel() && data.hasFilterExceptionChannel()) {
            if (data.hasSwearList() && data.containSwearWord(message)) {
                MessageEmbed embed = new EmbedBuilder()
                        .setTitle("필터링됨")
                        .setThumbnail(event.getAuthor().getAvatarUrl())
                        .setDescription("사용할 수 없는 단어가 포함된 메시지를 발견하여, 필터링 하였습니다.")
                        .setTimestamp(Instant.now())
                        .setColor(Color.RED)
                        .addField("[ 메시지 ]", "```" + message + "```", false)
                        .addField("[ 필터링된 단어 ]", "```" + data.getSwearWord(message) + "```", false)
                        .addField("[ 채널 ]", event.getChannel().getAsMention(), true)
                        .addField("[ 유저 ]", event.getAuthor().getAsMention(), true)
                        .build();
                data.getLogChannel().sendMessageEmbeds(embed).queue();
                event.getMessage().delete().queue();
            } else if (data.hasSwearList() && data.containsSpamWords(message)) {
                MessageEmbed embed = new EmbedBuilder().setTitle("필터링됨").setThumbnail(event.getAuthor().getAvatarUrl())
                        .setDescription("맛없는 스팸이 포함된 메시지를 발견하여, 필터링 하였습니다.").setTimestamp(Instant.now()).setColor(Color.RED)
                        .addField("[ 메시지 ]", "```" + message + "```", false)
                        .addField("[ 필터링된 단어 ]", "```" + data.getSwearWord(message) + "```", false)
                        .addField("[ 채널 ]", event.getChannel().getAsMention(), true)
                        .addField("[ 유저 ]", event.getAuthor().getAsMention(), true).build();
                data.getLogChannel().sendMessageEmbeds(embed).queue();
                event.getMessage().delete().queue();
            }
        }

        UserData userData = UserDataManager.getData().getUserData(event.getAuthor());
        if (userData != null && userData.isAllowedXP()) {
            XPManager.addMessageXP(event.getAuthor());
        }
        Date date = new Date();
        SimpleDateFormat format = new SimpleDateFormat("[HH:mm:ss.SSS]");
        String currDate = format.format(date);
        String channel = " [" + event.getGuild().getId() + "]";

        if (event.getChannelType().isThread()) {
            channel = channel + " [" + event.getChannel().asThreadChannel().getId() + "] [" + message_id + "] ";
        } else if (event.getChannelType().equals(ChannelType.TEXT) || Ticket.isTicket(event.getChannel().asTextChannel())) {
            channel = channel + " Ticket[" + channel_id + "] [" + message_id + "] ";
        } else {
            channel = channel + " [" + channel_id + "] [" + message_id + "] ";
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
                Attachments.cacheSticker(stic, message_id, channel_id);
                System.out.println(logg + stic.getIconUrl());
            });
        }
        if (!event.getMessage().getAttachments().isEmpty()) {
            event.getMessage().getAttachments().forEach(attach -> {
                Attachments.cacheAttachment(attach, message_id, channel_id);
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
