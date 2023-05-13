package me.mchdf.mcbot.message;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.guild.GuildData;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import org.jetbrains.annotations.NotNull;

import java.awt.*;
import java.time.Instant;

public class SwearMessageFilter {

    public static void execute(@NotNull MessageReceivedEvent event, GuildData data, String message) {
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
            data.setEntryLogChannel().sendMessageEmbeds(embed).queue();
            event.getMessage().delete().queue();
        } else if (data.hasSwearList() && data.containsSpamWords(message)) {
            MessageEmbed embed = new EmbedBuilder().setTitle("필터링됨").setThumbnail(event.getAuthor().getAvatarUrl())
                    .setDescription("스팸성 단어가 포함된 메시지를 발견하여, 필터링 하였습니다.").setTimestamp(Instant.now()).setColor(Color.RED)
                    .addField("[ 메시지 ]", "```" + message + "```", false)
                    .addField("[ 필터링된 단어 ]", "```" + data.getSwearWord(message) + "```", false)
                    .addField("[ 채널 ]", event.getChannel().getAsMention(), true)
                    .addField("[ 유저 ]", event.getAuthor().getAsMention(), true).build();
            data.setEntryLogChannel().sendMessageEmbeds(embed).queue();
            event.getMessage().delete().queue();
        }
    }

    public static void onZBC(@NotNull MessageReceivedEvent event, GuildData data, String message) {
        if (event.getMember().getRoles().contains(event.getGuild().getRoleById("671989651484966912")) || event.getMember().getRoles().contains(event.getGuild().getRoleById("671990343780270090"))) {
            return;
        }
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
    }
}
