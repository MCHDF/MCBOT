package me.mchdf.mcbot.commands;

import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.emoji.RichCustomEmoji;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Color;
import java.time.Instant;
import java.util.List;

public class GuildInfo extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(GuildInfo.class);
    private static final int MAX_EMOJIS_SHOWN = 12;

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("guild-info")) {
            return;
        }
        final Guild GUILD = event.getGuild();
        if (GUILD == null) {
            event.reply("이 명령어는 서버에서만 사용할 수 있습니다.").setEphemeral(true).queue();
            return;
        }
        event.deferReply(true).queue();
        GUILD.retrieveOwner().queue(
                owner -> event.getHook().sendMessageEmbeds(buildEmbed(GUILD, owner.getUser().getEffectiveName()).build()).queue(),
                error -> {
                    LOGGER.warn("길드 소유자 조회 실패: guild={}", GUILD.getId(), error);
                    event.getHook().sendMessageEmbeds(buildEmbed(GUILD, "알 수 없음").build()).queue();
                });
    }

    private static EmbedBuilder buildEmbed(Guild guild, String ownerName) {
        String guildName = guild.getName();
        EmbedBuilder embed = new EmbedBuilder()
                .setTitle(guildName)
                .setDescription("'" + guildName + "'에 대한 간단한 정보를 표시합니다.")
                .addField("[ 길드 소유자 ]", ownerName, true)
                .addField("[ 길드 생성일 ]", "<t:" + guild.getTimeCreated().toEpochSecond() + ":D>", true)
                .addBlankField(true)
                .addField("[ 멤버 ]", "**" + guild.getMemberCount() + "**명", true)
                .addField("[ 채널 ]", "**" + guild.getChannels().size() + "**개", true)
                .addField("[ 이모티콘 ]", emojiSummary(guild.getEmojis()), true)
                .setTimestamp(Instant.now());

        if (guild.getBoostCount() > 0) {
            embed.setColor(Color.MAGENTA)
                    .addField("[ 부스트 ]", "**" + guild.getBoostCount() + "**개", true)
                    .addField("[ 티어 ]", "**" + guild.getBoostTier().getKey() + "**", true);
        } else {
            embed.setColor(Color.CYAN);
        }

        embed.setThumbnail(guild.getIconUrl());
        String bannerUrl = guild.getBannerUrl();
        if (bannerUrl != null) {
            embed.setImage(bannerUrl + "?size=1024");
        }
        return embed;
    }

    private static String emojiSummary(List<RichCustomEmoji> emojis) {
        if (emojis.isEmpty()) {
            return "없음";
        }
        StringBuilder sb = new StringBuilder();
        int shown = Math.min(emojis.size(), MAX_EMOJIS_SHOWN);
        for (int i = 0; i < shown; i++) {
            sb.append(emojis.get(i).getAsMention());
        }
        int rest = emojis.size() - shown;
        if (rest > 0) {
            sb.append(" +").append(rest).append("개");
        }
        return sb.toString();
    }
}
