package me.mchdf.mcbot.commands;

import java.awt.Color;
import java.time.Instant;
import java.time.format.DateTimeFormatter;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.database.query.MCGuild;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.ApplicationInfo;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class About extends ListenerAdapter {

    private int channels = 0;
    private int users = 0;

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if(!event.getName().equals("about")) {
            return;
        }
        String guilds = String.valueOf(Main.bot.getGuilds().size());
            channels = 0;
            users = 0;
            MCGuild.getGuilds().forEach(guild -> {
                channels += guild.getChannels().size();
                users += guild.getMemberCount();
            });
            ApplicationInfo info = Main.bot.retrieveApplicationInfo().complete();
            User bot = Main.bot.getSelfUser();
            String createdAt = info.getTimeCreated().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
            MessageEmbed embed = new EmbedBuilder()
                    .setTitle(Main.bot.getSelfUser().getName() + "에 대해...")
                    .setDescription("여러가지 소소한 유틸과 재미를 위한 서비스를 제공하고 있어요!")
                    .addField("[ 봇 ]", "**" + bot.getAsTag() +"**", true)
                    .addField("[ 소유자 ]", "**" + info.getOwner().getAsTag() +"**", true)
                    .addField("[ 지역 ]", "🇰🇷", true)
                    .addField("[ 길드 ]", "**" + guilds + "**개", true)
                    .addField("[ 채널 ]", "**" + channels + "**개", true)
                    .addField("[ 유저 ]", "**" + users + "**명", true)
                    .addField("[ 생일 ]", createdAt, true)
                    .setFooter("Contact - " + info.getOwner().getAsTag())
                    .setTimestamp(Instant.now())
                    .setColor(new Color(255,192,235))
                    .setThumbnail(bot.getAvatarUrl())
                    .build();
            event.replyEmbeds(embed).setEphemeral(true).queue();
    }
}
