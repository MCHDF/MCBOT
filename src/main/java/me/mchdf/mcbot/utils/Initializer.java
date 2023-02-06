package me.mchdf.mcbot.utils;

import me.mchdf.mcbot.context.ContextMenuBot;
import me.mchdf.mcbot.SlashCommandBot;

public class Initializer {
    public static void on() {
        SwearFilter.initializeSwearFilterList();
        SwearFilter.InitializeSpamFilterList();
        SwearFilter.initializeZBCSwear();
        SwearFilter.InitializeZBCSpam();
        ContextMenuBot.initialize();
        SlashCommandBot.initialize();
    }
}