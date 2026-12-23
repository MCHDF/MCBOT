package me.mchdf.mcbot.ticket;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 열려 있는 티켓 하나의 기록 ({@code ticket_channel}의 한 행).
 *
 * @param threadId     대화를 옮겨 적는 스레드. 기록하지 않는 티켓이면 빈 문자열
 * @param logChannelId 그 스레드가 있는 채널. 설정의 기록 채널이 나중에 바뀌어도 이 티켓은 여기서 찾는다
 * @param buttonId     티켓을 연 버튼. 버튼이 지워진 뒤에도 남아 있음
 */
public record OpenTicket(@NotNull String threadId, @Nullable Long logChannelId, @Nullable Long buttonId) {

    /** 대화를 스레드에 옮겨 적는 티켓인지 */
    public boolean isLogged() {
        return !threadId.isEmpty();
    }
}
