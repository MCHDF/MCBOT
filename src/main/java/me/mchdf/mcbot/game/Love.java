package me.mchdf.mcbot.game;

import java.awt.Color;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.jetbrains.annotations.NotNull;

public class Love extends ListenerAdapter {

    // Just Funny
    @Override
    public void onSlashCommandInteraction(@NotNull SlashCommandInteractionEvent event) {
        if (!event.getName().equals("love")) {
            return;
        }

        Member user = event.getMember();

        try {
            int percent = SecureRandom.getInstanceStrong().nextInt(0, 100);
            int love = percent / 10;
            if (love >= 10) {
                love = 10;
            }
            String loveIndex = "💖".repeat(love) + "💔".repeat(10 - love);
            MessageEmbed embed = new EmbedBuilder()
                    .setAuthor(user.getNickname() != null ? user.getNickname() : user.getEffectiveName(), user.getAvatarUrl())
                    .setDescription("당신을 이만큼 사랑해요!")
                    .addField("💟 " + percent + "%", loveIndex, false)
                    .setColor(Color.decode("#ffa6d5"))
                    .build();
            event.replyEmbeds(embed).queue();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}
