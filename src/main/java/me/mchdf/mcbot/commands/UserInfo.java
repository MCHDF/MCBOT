package me.mchdf.mcbot.commands;

import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.jetbrains.annotations.NotNull;

import java.awt.Color;
import java.time.Instant;
import java.time.format.DateTimeFormatter;

public class UserInfo extends ListenerAdapter {

    @Override
    public void onSlashCommandInteraction(@NotNull SlashCommandInteractionEvent event) {
        String cmd = event.getName();

        if (cmd.equals("info")) {
            Member member;
            if (event.getOptions().isEmpty()) {
                member = event.getMember();
            } else {
                if (event.getGuild().getId().equals(Config.ZBC_GUILD_ID)) {
                    event.reply("현재 서버에서는 다른 유저의 정보 열람을 금지하고 있습니다.").setEphemeral(true).queue();
                    return;
                }
                member = event.getOption("user").getAsMember();
                if (member == null) {
                    event.reply("이 서버의 멤버가 아닌 유저의 정보는 볼 수 없습니다.").setEphemeral(true).queue();
                    return;
                }
            }

            String joinedAt = member.getTimeJoined().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
            String registeredAt = member.getUser().getTimeCreated().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
            String status = switch (member.getOnlineStatus()) {
                case ONLINE -> "온라인";
                case OFFLINE -> "오프라인";
                case IDLE -> "자리비움";
                case DO_NOT_DISTURB -> "방해금지";
                default -> "알수없음";
            };

            EmbedBuilder embed = new EmbedBuilder()
                    .setAuthor(member.getEffectiveName(), null, member.getEffectiveAvatarUrl())
                    .setTimestamp(Instant.now())
                    .setFooter(event.getGuild().getName())
                    .setThumbnail(member.getEffectiveAvatarUrl())
                    .addField("[ 닉네임 ]", member.getUser().getName(), true);
            if (member.getNickname() != null) {
                embed
                        .addField("[ 서버 닉네임 ]", member.getNickname(), true);
            }
            embed
                    .addField("[ 멘션 ]", member.getAsMention(), true)
                    .addField("[ 태그 ]", member.getUser().getName(), true)
                    .addField("[ 서버 가입일 ]", joinedAt, true)
                    .addField("[ 디스코드 가입일 ]", registeredAt, true)
                    .addField("[ ID ]", member.getId(), true)
                    .addField("[ 상태 ]", status, true);
            if (member.isBoosting()) {
                String boostedAt = member.getTimeBoosted().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
                embed
                        .setTitle("Boost!")
                        .addField("[ 부스트 ]", boostedAt, false)
                        .setColor(Color.decode("#FF79EF"));
            } else {
                embed.setColor(Color.CYAN);
            }
            event.replyEmbeds(embed.build()).setSuppressedNotifications(true).setEphemeral(true).queue();
        }
    }
}
