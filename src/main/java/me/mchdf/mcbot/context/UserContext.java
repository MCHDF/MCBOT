package me.mchdf.mcbot.context;

import java.awt.Color;
import java.time.Instant;

import me.mchdf.mcbot.Main;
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

            if (event.isFromGuild()) {
                Member member = Main.bot.getGuildById(event.getGuild().getId()).getMemberById(USER.getId());
                builder
                        .addField("[ Server Join ]", "<t:" + member.getTimeJoined().toEpochSecond() + ">", true);
                if (member.isBoosting()) {
                    builder
                            .setAuthor("Boost!")
                            .addField("[ Boosted? ]", "YES", true)
                            .setColor(Color.MAGENTA);
                } else {
                    builder.addField("[ Bossted? ]", " NO", true);
                }
            }

            event.deferReply(true).addEmbeds(builder.build()).queue();
        }
    }

}
