package me.mchdf.mcbot.commands;

import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.entities.emoji.RichCustomEmoji;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Color;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class GuildInfo extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(GuildInfo.class);

    private static final int MAX_EMOJIS_SHOWN = 12;

    /** 채널 요약에 보여줄 종류와 순서. 카테고리는 채널을 묶는 틀이라 세지 않는다. */
    private static final Map<ChannelType, String> CHANNEL_LABELS = channelLabels();

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("guild-info")) {
            return;
        }
        final Guild GUILD = event.getGuild();
        final Member VIEWER = event.getMember();
        if (GUILD == null || VIEWER == null) {
            event.reply("이 명령어는 서버에서만 사용할 수 있습니다.").setEphemeral(true).queue();
            return;
        }
        // 접속 중인 멤버 수는 Discord에 따로 물어봐야 해서 응답을 미뤄 둔다
        event.deferReply(true).queue();
        GUILD.retrieveMetaData().queue(
                meta -> sendInfo(event, GUILD, VIEWER, meta.getApproximatePresences()),
                error -> {
                    LOGGER.warn("길드 접속 인원 조회 실패 (guild {})", GUILD.getId(), error);
                    sendInfo(event, GUILD, VIEWER, null);
                });
    }

    /** 임베드를 만들다 실패해도 "생각 중" 상태로 남지 않도록 안내 문구라도 보낸다. */
    private static void sendInfo(SlashCommandInteractionEvent event, Guild guild, Member viewer,
                                 @Nullable Integer onlineCount) {
        try {
            event.getHook().sendMessageEmbeds(buildEmbed(guild, viewer, onlineCount).build()).queue();
        } catch (RuntimeException e) {
            LOGGER.error("길드 정보 임베드 생성 실패 (guild {})", guild.getId(), e);
            event.getHook().sendMessage("길드 정보를 불러오지 못했어요. 잠시 후 다시 시도해주세요.").queue();
        }
    }

    private static EmbedBuilder buildEmbed(Guild guild, Member viewer, @Nullable Integer onlineCount) {
        // 명령어를 쓴 멤버가 볼 수 있는 채널만 센다. 전체 개수를 보여주면 숨겨진 채널이 몇 개인지 드러난다.
        List<ChannelType> channelTypes = guild.getChannels().stream()
                .filter(channel -> viewer.hasPermission(channel, Permission.VIEW_CHANNEL))
                .map(GuildChannel::getType)
                .toList();
        long created = guild.getTimeCreated().toEpochSecond();
        List<RichCustomEmoji> emojis = guild.getEmojis();

        EmbedBuilder embed = new EmbedBuilder()
                .setTitle(guild.getName())
                .setDescription(guild.getDescription())
                .addField("[ 길드 소유자 ]", "<@" + guild.getOwnerId() + ">", true)
                .addField("[ 길드 생성일 ]", "<t:" + created + ":D> (<t:" + created + ":R>)", true)
                .addField("[ ID ]", guild.getId(), true)
                .addField("[ 멤버 ]", memberSummary(guild.getMemberCount(), onlineCount), true)
                .addField("[ 채널 ]", channelSummary(channelTypes), true)
                .addField("[ 역할 ]", "**" + roleCount(guild) + "**개", true)
                .addField("[ 이모티콘 " + emojis.size() + "개 ]", emojiSummary(emojis), false)
                .addField("[ 스티커 ]", "**" + guild.getStickers().size() + "**개", true)
                .setTimestamp(Instant.now());

        if (guild.getBoostCount() > 0) {
            embed.setColor(Color.MAGENTA)
                    .addField("[ 부스트 ]", "**" + guild.getBoostCount() + "**개 (티어 " + guild.getBoostTier().getKey() + ")", true);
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

    /** @everyone은 모든 서버에 있는 기본 역할이라 세지 않는다 (/info의 역할 목록과 같은 기준). */
    private static int roleCount(Guild guild) {
        Role everyone = guild.getPublicRole();
        return (int) guild.getRoles().stream().filter(role -> !role.equals(everyone)).count();
    }

    static String memberSummary(int memberCount, @Nullable Integer onlineCount) {
        String summary = "**" + memberCount + "**명";
        return onlineCount == null ? summary : summary + "\n접속 중 약 " + onlineCount + "명";
    }

    /** 넘겨받은 채널 중 카테고리를 뺀 채널 수와 종류별 개수. 예: "**16**개" 아래에 "텍스트 12 · 음성 3 · 포럼 1" */
    static String channelSummary(List<ChannelType> types) {
        Map<ChannelType, Integer> counts = new EnumMap<>(ChannelType.class);
        for (ChannelType type : types) {
            if (type != ChannelType.CATEGORY) {
                counts.merge(type, 1, Integer::sum);
            }
        }
        int total = 0;
        int labeled = 0;
        List<String> parts = new ArrayList<>();
        for (int count : counts.values()) {
            total += count;
        }
        for (Map.Entry<ChannelType, String> label : CHANNEL_LABELS.entrySet()) {
            Integer count = counts.get(label.getKey());
            if (count != null) {
                parts.add(label.getValue() + " " + count);
                labeled += count;
            }
        }
        if (total > labeled) {
            parts.add("기타 " + (total - labeled));
        }
        String summary = "**" + total + "**개";
        return parts.isEmpty() ? summary : summary + "\n" + String.join(" · ", parts);
    }

    private static Map<ChannelType, String> channelLabels() {
        Map<ChannelType, String> labels = new LinkedHashMap<>();
        labels.put(ChannelType.TEXT, "텍스트");
        labels.put(ChannelType.VOICE, "음성");
        labels.put(ChannelType.NEWS, "공지");
        labels.put(ChannelType.STAGE, "스테이지");
        labels.put(ChannelType.FORUM, "포럼");
        labels.put(ChannelType.MEDIA, "미디어");
        return labels;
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
