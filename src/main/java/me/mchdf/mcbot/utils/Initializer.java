package me.mchdf.mcbot.utils;

import me.mchdf.mcbot.context.ContextMenuBot;
import me.mchdf.mcbot.slash.SlashCommandBot;

public class Initializer {
    public static void on() {
        SwearFilter.initializeSwearFilterList();
        SwearFilter.InitializeSpamFilterList();
        ContextMenuBot.initialize();
        SlashCommandBot.initialize();
    }
}