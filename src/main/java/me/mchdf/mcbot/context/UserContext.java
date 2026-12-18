package me.mchdf.mcbot.context;

import java.awt.Color;
import java.time.Instant;

import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.events.interaction.command.UserContextInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class UserContext extends ListenerAdapter {

    @Override
    public void onUserContextInteraction(UserContextInteractionEvent event) {
        final User USER = event.getTarget();

        if (event.getName().equals("Get User Avartar")) {
            if (USER.getAvatarUrl() == null) {
                event.reply("아바타가 존재하지 않습니다.").setEphemeral(true).queue();
            } else {
                event.reply(USER.getAvatarUrl()).setEphemeral(true).queue();
            }
        } else if (event.getName().equals("Show User Profile")) {

            EmbedBuilder builder = new EmbedBuilder()
                    .setTitle(USER.getName())
                    .addField("[ Tag ]", USER.getName(), true)
                    .addField("[ Mention ]", USER.getAsMention(), true)
                    .addBlankField(true)
                    .addField("[ Register ]", "<t:" + USER.getTimeCreated().toEpochSecond() + ">", true)
                    .setColor(Color.CYAN)
                    .setTimestamp(Instant.now())
                    .setThumbnail(USER.getAvatarUrl());

            // 대상이 이 서버의 멤버일 때만 서버 관련 정보를 덧붙인다.
            Member member = event.getTargetMember();
            if (member != null) {
                builder
                        .addField("[ Server Join ]", "<t:" + member.getTimeJoined().toEpochSecond() + ">", true);
                if (member.isBoosting()) {
                    builder
                            .setAuthor("Boost!")
                            .addField("[ Boosted? ]", "YES", true)
                            .setColor(Color.MAGENTA);
                } else {
                    builder.addField("[ Boosted? ]", "NO", true);
                }
            }

            event.replyEmbeds(builder.build()).setEphemeral(true).queue();
        }
    }

}
