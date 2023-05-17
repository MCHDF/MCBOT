package me.mchdf.mcbot.commands;

import me.mchdf.mcbot.log.EntryChannel;
import me.mchdf.mcbot.log.MessageLogChannel;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class LogChannelManager extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(LogChannelManager.class);

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("log")) {
            return;
        }
        LOGGER.info("로그 명령어 사용됨");
        try {
            switch (event.getOption("type").getAsString()) {
                case "log_entry" -> EntryChannel.showEntrySettingInterface(event);
                case "log_message" -> MessageLogChannel.showMessageLogSetMain(event);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

    }
}
