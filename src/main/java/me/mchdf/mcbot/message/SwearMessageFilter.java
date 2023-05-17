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
        if (data.hasSpamList() && data.containsSpamWords(message)) {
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
}
