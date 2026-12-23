package me.mchdf.mcbot.ticket;

import java.util.Set;

import org.jetbrains.annotations.Nullable;

/**
 * 티켓 안내문의 버튼 하나와, 그 버튼으로 연 티켓에 올릴 안내문.
 *
 * @param id             저장된 버튼의 번호. 아직 저장하지 않았으면 {@link #NEW}
 * @param enabled        끄면 안내문에 눌리지 않는 버튼으로 남고, 이 버튼으로 새 티켓을 만들 수 없음. 이미 열린 티켓은 그대로 씀
 * @param emoji          유니코드 이모지 또는 {@code <:이름:ID>}. 없으면 null
 * @param mentionRoleIds 티켓이 열리면 멘션할 역할. 그 티켓을 볼 수 있게 되고, 비어 있어도 됨
 * @param legacyType     예전 고정 버튼(TicketType)에서 옮겨 온 버튼이면 그 이름
 */
public record TicketButton(long id, boolean enabled, String label, @Nullable String emoji, String ticketTitle, String ticketMessage,
                           Set<Long> mentionRoleIds, @Nullable String legacyType) {

    public static final long NEW = 0;

    public TicketButton {
        mentionRoleIds = Set.copyOf(mentionRoleIds);
    }

    public TicketButton withId(long id) {
        return new TicketButton(id, enabled, label, emoji, ticketTitle, ticketMessage, mentionRoleIds, legacyType);
    }
}
