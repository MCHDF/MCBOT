package me.mchdf.mcbot.message;

import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.utils.Alert;
import me.mchdf.mcbot.utils.SwearFilter;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.concrete.PrivateChannel;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import org.jetbrains.annotations.NotNull;

import java.awt.*;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

public class SwearMessageFilter {

    public static void executeZBC(@NotNull MessageReceivedEvent event, GuildData data, String message) {
        if (event.getMember().hasPermission(Permission.MODERATE_MEMBERS)) {
            return;
        }

        for (String s : SwearFilter.acceptList) {
            if (message.contains(s)) {
                return;
            }
        }

        for (String s : SwearFilter.getZBCSpamList()) {
            if (message.contains(s)) {
                Member member = event.getMember();
                member.timeoutFor(2, TimeUnit.DAYS).reason("스팸 메시지 적발\n'" + message + "'").queue();

                TextChannel alertChannel = event.getGuild().getTextChannelById("931551653998510100");
                EmbedBuilder builder = new EmbedBuilder()
                        .setTitle("스팸 감지")
                        .setDescription("사용할 수 없는 단어가 포함된 메시지를 발견하였습니다.")
                        .setColor(Color.RED)
                        .setTimestamp(Instant.now())
                        .addField("[ 멤버 ]", event.getAuthor().getAsMention(), true)
                        .addField("[ 메시지 ]", "```" + message + "```", true)
                        .addField("[ 채널 ]", event.getChannel().getAsMention(), true);
                alertChannel.sendMessageEmbeds(builder.build()).queue();

                EmbedBuilder privated = new EmbedBuilder()
                        .setDescription("스팸 메시지를 서버에 전송하여 타임아웃이 적용되었습니다.")
                        .setTitle("CounterOnline 스팸 감지")
                        .setColor(Color.RED)
                        .setTimestamp(Instant.now())
                        .setFooter("MCHDF#9999")
                        .addField("[ 사유 ]", Alert.TIMEOUT_REASON_INVITE_SPAM, true)
                        .addField("[ 적발된 메시지 ]", "```" + message + "```", true);

                PrivateChannel privateChannel = member.getUser().openPrivateChannel().complete();
                privateChannel.sendMessageEmbeds(privated.build()).queue();
                System.out.println(event.getMessage().getContentDisplay());
                event.getMessage().delete().queue();
                return;
            }
        }
    }
}
