package me.mchdf.mcbot.context;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.Main;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.commands.Command;
import net.dv8tion.jda.api.interactions.commands.build.Commands;

public class ContextMenuBot extends ListenerAdapter {
    
    private static final Logger LOGGER = LoggerFactory.getLogger(ContextMenuBot.class);
    public static void initialize() {
        LOGGER.info("Context Menu Initialize...");
        Main.bot.updateCommands().addCommands(
            Commands.context(Command.Type.USER, "Get User Avartar"),
            Commands.context(Command.Type.MESSAGE, "Count Words"),
            Commands.context(Command.Type.USER, "Show User Profile"),
            Commands.context(Command.Type.USER, "OneShot Information")
        ).queue();
        
        LOGGER.info("Context Menu Initialize Done!");
    }
}
