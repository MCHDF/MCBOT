package me.mchdf.mcbot.xp;

import org.jetbrains.annotations.NotNull;

import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;

public class XPMaintance{

    public void onSlashCommandInteraction(@NotNull SlashCommandInteractionEvent event) {
        if(event.getOption("xp-main").getAsString().equals("관리")) {

        } 
    }
}
