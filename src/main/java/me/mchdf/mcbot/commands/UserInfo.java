package me.mchdf.mcbot.commands;

import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.OnlineStatus;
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
        if (!event.getName().equals("info")) {
            return;
        }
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
            if (!isSelf && guild.getId().equals(Config.ZBC_GUILD_ID)) {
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
