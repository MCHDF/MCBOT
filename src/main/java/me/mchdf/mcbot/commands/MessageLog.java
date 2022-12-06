package me.mchdf.mcbot.commands;

import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MessageLog extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(MessageLog.class);

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if(event.getName().equals("로그")) {
            event.reply("준비중").setEphemeral(true).queue();
        }
    }
}