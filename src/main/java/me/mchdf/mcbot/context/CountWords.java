package me.mchdf.mcbot.context;

import net.dv8tion.jda.api.events.interaction.command.MessageContextInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class CountWords extends ListenerAdapter {
    
    @Override
    public void onMessageContextInteraction(MessageContextInteractionEvent event) {
        if (event.getName().equals("Count Words")) {
            int attachSize = event.getTarget().getAttachments().size();
            int messages = event.getTarget().getContentRaw().length();
            int messageNoSpace = event.getTarget().getContentDisplay().replace(" ", "").length();
            event.reply("문자 수(공백 포함): " + messages + "\n문자 수: " + messageNoSpace + "\n첨부 파일: " + attachSize).setEphemeral(true).queue();
        }
    }

}
