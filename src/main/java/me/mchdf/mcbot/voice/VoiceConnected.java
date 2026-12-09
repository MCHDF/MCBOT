package me.mchdf.mcbot.voice;

import org.jetbrains.annotations.NotNull;

import me.mchdf.mcbot.log.LogCards;
import me.mchdf.mcbot.log.LogEvent;
import me.mchdf.mcbot.log.LogRouter;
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
                LogCards.send(logChannel, LogCards.voiceMoved(member, left, joined)).queue();
            }
        } else if (joined != null) {
            TextChannel logChannel = LogRouter.target(event.getGuild(), LogEvent.VOICE_JOIN, bot, joined);
            if (logChannel != null) {
                LogCards.send(logChannel, LogCards.voiceJoined(member, joined)).queue();
            }
        } else if (left != null) {
            TextChannel logChannel = LogRouter.target(event.getGuild(), LogEvent.VOICE_LEAVE, bot, left);
            if (logChannel != null) {
                LogCards.send(logChannel, LogCards.voiceLeft(member, left)).queue();
            }
        }
    }
}
