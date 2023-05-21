package me.mchdf.mcbot.commands;

import me.mchdf.mcbot.xp.XPManager;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.awt.*;

public class XP extends ListenerAdapter {


    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if(!event.getName().equals("xp")) {
            return;
        }

        switch (event.getOption("option").getAsString()) {
            case "xp_ranking" -> {
                showRanking(event);
            }
        }
    }

    public static void showRanking(SlashCommandInteractionEvent event) {
        event.replyEmbeds(XPManager.getMCXPRanking(event.getUser())).queue();
    }
}
