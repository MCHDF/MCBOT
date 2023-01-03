package me.mchdf.mcbot.commands;

import java.awt.Color;
import java.time.Instant;

import me.mchdf.mcbot.Main;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class Ping extends ListenerAdapter {

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {

        if (!event.getName().equals("ping")) {
            return;
        }

        long rest = Main.bot.getRestPing().complete();

        MessageEmbed embed = new EmbedBuilder()
                .setTitle("Ping!")
                .setColor(Color.GREEN)
                .setTimestamp(Instant.now())
                .setDescription("저와의 거리는 이정도네요!")
                .addField("Rest Ping", "```" + rest + "ms```", true)
                .addField("Gateway Ping", "```" + Main.bot.getGatewayPing() + "ms```", true)
                .setFooter("Powered by MCBOT")
                .build();
        event.replyEmbeds(embed).setEphemeral(true).queue();
    }
}
