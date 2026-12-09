package me.mchdf.mcbot.voice;

import java.awt.Color;
import java.time.Instant;

import org.jetbrains.annotations.NotNull;

import me.mchdf.mcbot.log.LogEvent;
import me.mchdf.mcbot.log.LogRouter;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.unions.AudioChannelUnion;
import net.dv8tion.jda.api.events.guild.voice.GuildVoiceUpdateEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

/**
 * 음성 채널 입장 · 퇴장 · 이동 로그.
 */
public class VoiceConnected extends ListenerAdapter {

    @Override
    public void onGuildVoiceUpdate(@NotNull GuildVoiceUpdateEvent event) {
        Member member = event.getMember();
        boolean bot = member.getUser().isBot() || member.getUser().isSystem();
        AudioChannelUnion joined = event.getChannelJoined();
        AudioChannelUnion left = event.getChannelLeft();

        if (joined != null && left != null) {
            // 이동은 한 건으로 기록 (두 채널이 모두 제외 채널일 때만 생략)
            TextChannel logChannel = LogRouter.target(event.getGuild(), LogEvent.VOICE_MOVE, bot, left, joined);
            if (logChannel != null) {
                send(logChannel, member, "**" + member.getUser().getName() + "** 님이 " + left.getAsMention() + " → " + joined.getAsMention() + " 채널로 이동함.",
                        "Channel = " + left.getId() + " -> " + joined.getId(), Color.blue);
            }
        } else if (joined != null) {
            TextChannel logChannel = LogRouter.target(event.getGuild(), LogEvent.VOICE_JOIN, bot, joined);
            if (logChannel != null) {
                send(logChannel, member, "**" + member.getUser().getName() + "** 님이 " + joined.getAsMention() + " 채널에 입장함.",
                        "Channel = " + joined.getId(), Color.green);
            }
        } else if (left != null) {
            TextChannel logChannel = LogRouter.target(event.getGuild(), LogEvent.VOICE_LEAVE, bot, left);
            if (logChannel != null) {
                send(logChannel, member, "**" + member.getUser().getName() + "** 님이 " + left.getAsMention() + " 채널에서 퇴장함.",
                        "Channel = " + left.getId(), Color.red);
            }
        }
    }

    private static void send(TextChannel logChannel, Member member, String description, String channelIds, Color color) {
        String nickName = member.getNickname() != null ? member.getNickname() : "";
        logChannel.sendMessageEmbeds(
                new EmbedBuilder()
                        .setAuthor(member.getUser().getName(), null, member.getEffectiveAvatarUrl())
                        .setDescription(description)
                        .addField("**User**", member.getAsMention() + " " + nickName, false)
                        .addField("**ID**", "```javascript\nUser = " + member.getId() + "\n" + channelIds + "```", false)
                        .setFooter(member.getGuild().getName())
                        .setTimestamp(Instant.now())
                        .setColor(color)
                        .build()
        ).queue();
    }
}
