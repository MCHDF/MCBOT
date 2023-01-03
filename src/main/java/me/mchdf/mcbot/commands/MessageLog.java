package me.mchdf.mcbot.commands;

import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MessageLog extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(MessageLog.class);

    final String TYPE_MESSAGE_DELETE = "type:message_delete_log";
    final String TYPE_MESSAGE_UPDATE = "type:message_update_log";

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if(!event.getName().equals("로그")) {
            return;
        }

        event.reply("준비중").setEphemeral(true).queue();
        /*
         * 욕설 필터링 로그
         * 메세지 삭제 수정 로그
         * 멤버 입퇴장 로그
         */

        switch (event.getOption("type").getAsString()) {
            case "type:message_delete_log":
                break;
            case "type:message_update_log":
                break;
            case "type:member_join_exit":
                break;
            default:
                break;
        }

    }
}