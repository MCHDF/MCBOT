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
        if (!event.getUser().getId().equals(Config.OWNER_ID)) {
            return;
        }

        if (!event.getName().equals("status")) {
            return;
        }

        MessageEmbed embed = new EmbedBuilder()
                .setTimestamp(Instant.now())
                .setTitle("MC's Ubuntu Status Monitor")
                .setColor(Color.GREEN)
                .addField(GlancesAPI.cpuField())
                .addField(GlancesAPI.memField())
                .addField("Uptime", GlancesAPI.getUptime(), false)
                .setFooter("Powered by Glances")
                .build();
        event.replyEmbeds(embed).queue();
    }
}