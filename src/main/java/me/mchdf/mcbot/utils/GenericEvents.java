package me.mchdf.mcbot.utils;

import net.dv8tion.jda.api.events.GenericEvent;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GenericEvents extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(GenericEvents.class);

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        String guildName = event.getGuild().getName();
        String channelName = event.getChannel().getName();
        String userName = event.getMember().getNickname() != null ? event.getUser().getName() + "(" + event.getMember().getNickname() + ")" : event.getUser().getName();
        String cmdName = event.getName();

        LOGGER.info(guildName + ">>" + channelName + ">>" + userName + ">>" + cmdName);
    }
}
