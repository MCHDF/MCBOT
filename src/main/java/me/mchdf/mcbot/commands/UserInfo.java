package me.mchdf.mcbot.commands;

import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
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
            Member member = event.getOption("user").getAsMember() != null ? event.getOption("user").getAsMember() : event.getMember();

            if(member == null) {
                member = event.getMember();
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
                    .setAuthor(member.getNickname(), member.getUser().getAvatarUrl(), member.getUser().getAvatarUrl())
                    .setTimestamp(Instant.now())
                    .setFooter(event.getGuild().getName())
                    .setThumbnail(member.getUser().getAvatarUrl())
                    .addField("[ 닉네임 ]", member.getUser().getName(), true);
            if (member.getNickname() != null) {
                embed
                        .addField("[ 서버 닉네임 ]", member.getNickname(), true);
            }
            embed
                    .addField("[ 멘션 ]", member.getAsMention(), true)
                    .addField("[ 태그 ]", member.getUser().getAsTag(), true)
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
            embed
                    .build();
            event.replyEmbeds(embed.build()).setEphemeral(true).queue();
        }
    }
}
