package me.mchdf.mcbot.commands;

import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class FilterExceptionChannel extends ListenerAdapter {
    
    @Override
    public void onMessageReceived(MessageReceivedEvent event) {
        String cmd = event.getMessage().getContentDisplay();

        if(cmd.equals("!필터링")) {
            // Todo
            // 로그 설정 인터페이스와 동일하게 작성
            // 채널을 최대 5개까지 설정 가능하도록 지정
            // GuildData - 채널ID(String)으로된 리스트 추가
            // 데이터베이스 저장 - 리스트를 문자열로 변환 ex) "1234, 5678, 12468, 438657"
            // 객체를 생성할때 ',' 를 제거하면서 아이디를 리스트에 저장
            // 디스코드 자체 콘텐츠 필터링 기능이 베타 출시됨으로 인해, 해당 기능 보류
            return;
        }
    }
}
