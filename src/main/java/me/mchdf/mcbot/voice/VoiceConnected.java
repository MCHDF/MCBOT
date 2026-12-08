package me.mchdf.mcbot.voice;

import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.unions.AudioChannelUnion;
import net.dv8tion.jda.api.events.guild.voice.GuildVoiceUpdateEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.awt.*;
import java.time.Instant;

public class VoiceConnected extends ListenerAdapter {

    @Override
    public void onGuildVoiceUpdate(GuildVoiceUpdateEvent event) {
        if (GuildDataManager.getData().fromGuild(event.getGuild()) == null) {
            return;
        }

        GuildData data = GuildDataManager.getData().fromGuild(event.getGuild());
        if (!data.hasVoiceEntryLogChannel()) {
            return;
        }
        TextChannel logChannel = data.getVoiceEntryLogChannel();
        Member member = event.getMember();
        String nickName = member.getNickname() != null ? member.getNickname() : "";
        String name = member.getUser().getName();
        AudioChannelUnion joinedChannel = event.getChannelJoined();
        AudioChannelUnion leftedChannel = event.getChannelLeft();
        if (joinedChannel != null) {
            logChannel.sendMessageEmbeds(
                    new EmbedBuilder()
                            .setAuthor(name, member.getAvatarUrl(), member.getAvatarUrl())
                            .setDescription("**" + name + "** 님이 " + joinedChannel.getAsMention() + " 채널에 입장함.")
                            .addField("**User**", member.getAsMention() + " " + nickName, false)
                            .addField("**Channel**", joinedChannel.getAsMention(), false)
                            .addField("**ID**", "```javascript\n" + "User = " + member.getId() + "\nChannel = " + joinedChannel.getId() + "```", false)
                            .setFooter(event.getGuild().getName())
                            .setTimestamp(Instant.now())
                            .setColor(Color.green)
                            .build()
            ).queue();
        }
        if (leftedChannel != null) {
            logChannel.sendMessageEmbeds(
                    new EmbedBuilder()
                            .setAuthor(name, member.getAvatarUrl(), member.getAvatarUrl())
                            .setDescription("**" + name + "** 님이 " + leftedChannel.getAsMention() + " 채널에서 퇴장함.")
                            .addField("**User**", member.getAsMention() + " " + nickName, false)
                            .addField("**Channel**", leftedChannel.getAsMention(), false)
                            .addField("**ID**", "```javascript\n" + "User = " + member.getId() + "\nChannel = " + leftedChannel.getId() + "```", false)
                            .setFooter(event.getGuild().getName())
                            .setTimestamp(Instant.now())
                            .setColor(Color.red)
                            .build()
            ).queue();
        }
    }
}
