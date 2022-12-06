package me.mchdf.mcbot.commands;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class CountCh extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(CountCh.class);

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if(event.getName().equals("카운트채널")) {
            event.reply("준비중").setEphemeral(true).queue();
        }

        /* Todo
         * 멤버 카운트 채널 지정, 삭제
         * 카운트 채널 이름 변경
         */
    }
}
