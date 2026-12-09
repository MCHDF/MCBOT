package me.mchdf.mcbot.utils;

import me.mchdf.mcbot.SlashCommandBot;

public class Initializer {
    public static void on() {
        // 슬래시 명령어와 컨텍스트 메뉴를 함께 등록합니다.
        SlashCommandBot.initialize();
    }
}
