package me.mchdf.mcbot.context;

import net.dv8tion.jda.api.events.interaction.command.MessageContextInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class CountWords extends ListenerAdapter {
    
    @Override
    public void onMessageContextInteraction(MessageContextInteractionEvent event) {
        if (event.getName().equals("Count Words")) {
            int attachSize = event.getTarget().getAttachments().size();
            // 두 값 모두 화면에 보이는 내용 기준으로 센다 (멘션은 <@id>가 아니라 @이름).
            String content = event.getTarget().getContentDisplay();
            int messages = content.length();
            int messageNoSpace = content.replaceAll("\\s", "").length();
            event.reply("문자 수(공백 포함): " + messages + "\n문자 수: " + messageNoSpace + "\n첨부 파일: " + attachSize).setEphemeral(true).queue();
        }
    }

}
