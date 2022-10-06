package me.mchdf.mcbot.game;

import java.awt.Color;
import java.util.concurrent.ThreadLocalRandom;

import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.User;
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

        User user = event.getUser();

        int percent = ThreadLocalRandom.current().nextInt(0, 100);
        int love = percent / 10;
        if (love >= 10) {
            love = 10;
        }
        String loveIndex = "💖".repeat(love) + "💔".repeat(10 - love);
        MessageEmbed embed = new EmbedBuilder()
                .setAuthor(user.getName(), user.getAvatarUrl(), user.getAvatarUrl())
                .setDescription("당신을 이만큼 사랑해요!")
                .addField("💟 " + percent + "%", loveIndex, false)
                .setColor(Color.PINK)
                .build();
        event.replyEmbeds(embed).queue();
    }
}
