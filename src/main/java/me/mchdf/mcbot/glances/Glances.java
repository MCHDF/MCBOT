package me.mchdf.mcbot.glances;

import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.awt.*;
import java.time.Instant;

public class Glances extends ListenerAdapter {

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {

        if (!event.getName().equals("status")) {
            return;
        }

        EmbedBuilder builder = new EmbedBuilder();
        builder
                .setTitle("MCHDF's Server Status")
                .setColor(Color.CYAN)
                .setTimestamp(Instant.now());
        switch (event.getOption("type").getAsString()) {
            case "status_cpu" -> {

            }
            case "status_mem" -> {

            }
            case "status_sys" -> {

            }
            case "status_all" -> {

            }
            case "status_admin" -> {
                builder
                        .addField("[ System ]", "```json\n" + GlancesAPI.getSystemInfo().toString() + "```", false)
                        .addField("[ CPU ]", "```json\n" + GlancesAPI.getCPU().toString() + "```", false)
                        .addField("[ Memory ]", "```json\n" + GlancesAPI.getMemory().toString() + "```", false)
                        .addField("[ Uptime ]", "```json\n" + GlancesAPI.getUptime() + "```", false)
                        .setFooter(String.valueOf(GlancesAPI.getStatus()));
                event.replyEmbeds(builder.build()).setEphemeral(true).queue();
            }
        }
    }
}