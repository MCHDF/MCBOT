package me.mchdf.mcbot.guild;

import java.awt.Color;
import java.time.Instant;

import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel;
import net.dv8tion.jda.api.events.guild.member.GuildMemberJoinEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GuildMemberAdd extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(GuildMemberAdd.class);

    @Override
    public void onGuildMemberJoin(@NotNull GuildMemberJoinEvent event) {
        GuildData guildData = GuildDataManager.getData().getGuildData(event.getGuild());
        TextChannel logChannel = guildData.setEntryLogChannel();
        VoiceChannel countChannel = guildData.getCountChannel();
        if (logChannel != null) {
            MessageEmbed embed = new EmbedBuilder()
                    .setTitle("환영합니다!")
                    .setColor(Color.GREEN)
                    .setTimestamp(Instant.now())
                    .setThumbnail(event.getUser().getAvatarUrl())
                    .setFooter(event.getGuild().getName())
                    .addField("[ 이름 ]", event.getMember().getUser().getName(), true)
                    .addField("[ 태그 ]", event.getMember().getAsMention(), true).build();
            logChannel.sendMessageEmbeds(embed).queue();
            guildData.addMemberCount();
        }
        if (countChannel != null) {
            countChannel.getManager().setName(guildData.getCountChannelTitle() + guildData.getMemberCount()).queue();
            LOGGER.debug("'" + event.getGuild().getName() + "' 길드에 유저 추가 (" + guildData.getMemberCount() + ")");
        }
    }
}
