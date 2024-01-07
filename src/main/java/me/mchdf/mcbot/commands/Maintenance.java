package me.mchdf.mcbot.commands;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.jetbrains.annotations.NotNull;

import java.awt.*;
import java.time.Instant;

public class Maintenance extends ListenerAdapter {

    @Override
    public void onMessageReceived(@NotNull MessageReceivedEvent event) {
        if(event.getAuthor().getId().equals(Config.OWNER_ID) && event.getMessage().getContentDisplay().equals(".점검")) {
            event.getMessage().delete().queue();
            MessageEmbed embed = new EmbedBuilder()
                    .setTitle("점검")
                    .setColor(Color.RED)
                    .setDescription("현재 봇이 점검중이에요...자세한 사항은 아래를 확인해주세요!")
                    .addField("[ 사유 ]", "```테스트 메시지에요!```",false)
                    .addField("[ 소요시간 ]", "```그런거 없어요.```",false)
                    .setTimestamp(Instant.now())
                    .setThumbnail(Main.bot.getSelfUser().getAvatarUrl())
                    .setFooter("MCHDF#9999")
                    .build();
            event.getChannel().sendMessageEmbeds(embed).queue();
        }
    }
}
