package me.mchdf.mcbot.commands;

import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.util.List;
import java.util.TimerTask;

public class ChatClear extends ListenerAdapter {

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (event.getName().equals("clear")) {
            int size = event.getOption("number").getAsInt();
            List<Message> msg = event.getChannel().getHistory().retrievePast(size).complete();

            event.getChannel().purgeMessages(msg);
            event.getChannel().sendMessage("🗑️ 메시지 `" + size + "` 개를 삭제하였습니다. 🗑").setSuppressedNotifications(true).queue();
        }
    }
}
