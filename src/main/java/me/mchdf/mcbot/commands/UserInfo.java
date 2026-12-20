package me.mchdf.mcbot.commands;

import me.mchdf.mcbot.database.query.MCGuild;
import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.OnlineStatus;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import org.jetbrains.annotations.NotNull;

import java.awt.Color;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

public class UserInfo extends ListenerAdapter {

    static final int MAX_ROLES_SHOWN = 15;

    private static final Color BOOST_COLOR = Color.decode("#FF79EF");

    @Override
    public void onSlashCommandInteraction(@NotNull SlashCommandInteractionEvent event) {
        switch (event.getName()) {
            case "info" -> onInfo(event);
            case "info-manager" -> onInfoManager(event);
            default -> { }
        }
    }

    private static void onInfo(SlashCommandInteractionEvent event) {
        Guild guild = event.getGuild();
        Member self = event.getMember();
        if (guild == null || self == null) {
            event.reply("이 명령어는 서버에서만 사용할 수 있습니다.").setEphemeral(true).queue();
            return;
        }

        Member member = self;
        OptionMapping option = event.getOption("user");
        if (option != null) {
            boolean isSelf = option.getAsUser().getIdLong() == self.getIdLong();
            if (!canView(isSelf, isOthersAllowed(guild))) {
                event.reply("현재 서버에서는 다른 유저의 정보 열람을 금지하고 있습니다.").setEphemeral(true).queue();
                return;
            }
            member = option.getAsMember();
            if (member == null) {
                event.reply("이 서버의 멤버가 아닌 유저의 정보는 볼 수 없습니다.").setEphemeral(true).queue();
                return;
            }
        }

        event.replyEmbeds(buildEmbed(guild, member).build()).setEphemeral(true).queue();
    }

    private static void onInfoManager(SlashCommandInteractionEvent event) {
        Guild guild = event.getGuild();
        Member self = event.getMember();
        if (guild == null || self == null) {
            event.reply("이 명령어는 서버에서만 사용할 수 있습니다.").setEphemeral(true).queue();
            return;
        }
        // 서버 설정에서 명령어 권한을 바꿔도 관리자만 설정을 바꿀 수 있게 한 번 더 확인
        if (!self.hasPermission(Permission.ADMINISTRATOR)) {
            event.reply("관리자만 사용할 수 있는 명령어입니다.").setEphemeral(true).queue();
            return;
        }
        GuildData data = GuildDataManager.getData().fromGuild(guild);
        OptionMapping option = event.getOption("option");
        if (data == null || option == null) {
            event.reply("서버 설정을 불러오지 못했어요. 잠시 후 다시 시도해주세요.").setEphemeral(true).queue();
            return;
        }

        switch (option.getAsString()) {
            case "info_allow" -> setOthersAllowed(event, data, true);
            case "info_deny" -> setOthersAllowed(event, data, false);
            default -> event.reply("현재 설정: " + othersAllowedLabel(data.isInfoOthersAllowed()))
                    .setEphemeral(true).queue();
        }
    }

    private static void setOthersAllowed(SlashCommandInteractionEvent event, GuildData data, boolean allowed) {
        if (!MCGuild.saveInfoOthersAllowed(data.getID(), allowed)) {
            event.reply("설정을 저장하지 못했어요. 잠시 후 다시 시도해주세요.").setEphemeral(true).queue();
            return;
        }
        data.setInfoOthersAllowed(allowed);
        event.reply("설정을 저장했어요: " + othersAllowedLabel(allowed)).setEphemeral(true).queue();
    }

    private static boolean isOthersAllowed(Guild guild) {
        GuildData data = GuildDataManager.getData().fromGuild(guild);
        return data == null || data.isInfoOthersAllowed();
    }

    /** 자기 자신은 언제나 볼 수 있고, 다른 멤버는 서버가 허용했을 때만 볼 수 있다. */
    static boolean canView(boolean isSelf, boolean othersAllowed) {
        return isSelf || othersAllowed;
    }

    static String othersAllowedLabel(boolean allowed) {
        return allowed
                ? "`/info`로 다른 유저의 정보를 볼 수 **있습니다**."
                : "`/info`로 다른 유저의 정보를 볼 수 **없습니다**. (자기 자신만 조회 가능)";
    }

    private static EmbedBuilder buildEmbed(Guild guild, Member member) {
        User user = member.getUser();
        EmbedBuilder embed = new EmbedBuilder()
                .setAuthor(member.getEffectiveName(), null, member.getEffectiveAvatarUrl())
                .setThumbnail(member.getEffectiveAvatarUrl())
                .setFooter(guild.getName())
                .setTimestamp(Instant.now())
                .addField("[ 사용자명 ]", user.getName() + (user.isBot() ? " `BOT`" : ""), true);
        if (user.getGlobalName() != null) {
            embed.addField("[ 표시 이름 ]", user.getGlobalName(), true);
        }
        if (member.getNickname() != null) {
            embed.addField("[ 서버 닉네임 ]", member.getNickname(), true);
        }
        embed.addField("[ 멘션 ]", member.getAsMention(), true)
                .addField("[ ID ]", member.getId(), true)
                .addField("[ 상태 ]", statusLabel(member.getOnlineStatus()), true)
                .addField("[ 서버 가입일 ]", timestamp(member.getTimeJoined()), true)
                .addField("[ 디스코드 가입일 ]", timestamp(user.getTimeCreated()), true);

        List<String> roles = member.getRoles().stream().map(Role::getAsMention).toList();
        embed.addField("[ 역할 " + roles.size() + "개 ]", roleSummary(roles), false);

        OffsetDateTime boostedAt = member.getTimeBoosted();
        if (boostedAt != null) {
            embed.setTitle("Boost!")
                    .addField("[ 부스트 ]", timestamp(boostedAt), false)
                    .setColor(BOOST_COLOR);
        } else {
            embed.setColor(Color.CYAN);
        }
        return embed;
    }

    /** 날짜와 "n일 전" 형태의 상대 시간을 함께 보여주는 Discord 타임스탬프. */
    static String timestamp(OffsetDateTime time) {
        long epoch = time.toEpochSecond();
        return "<t:" + epoch + ":D> (<t:" + epoch + ":R>)";
    }

    static String statusLabel(OnlineStatus status) {
        return switch (status) {
            case ONLINE -> "온라인";
            case OFFLINE, INVISIBLE -> "오프라인";
            case IDLE -> "자리비움";
            case DO_NOT_DISTURB -> "방해금지";
            default -> "알수없음";
        };
    }

    /** 역할 멘션을 최대 {@link #MAX_ROLES_SHOWN}개까지 나열하고 나머지는 개수로 줄인다. */
    static String roleSummary(List<String> roleMentions) {
        if (roleMentions.isEmpty()) {
            return "없음";
        }
        int shown = Math.min(roleMentions.size(), MAX_ROLES_SHOWN);
        String summary = String.join(" ", roleMentions.subList(0, shown));
        int rest = roleMentions.size() - shown;
        return rest > 0 ? summary + " +" + rest + "개" : summary;
    }
}
