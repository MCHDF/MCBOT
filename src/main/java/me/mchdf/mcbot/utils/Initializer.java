package me.mchdf.mcbot.utils;

import me.mchdf.mcbot.context.ContextMenuBot;
import me.mchdf.mcbot.SlashCommandBot;

public class Initializer {
    public static void on() {
        SwearFilter.InitializeZBCSpam();
        ContextMenuBot.initialize();
        SlashCommandBot.initialize();
    }
}