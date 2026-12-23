package me.mchdf.mcbot.ticket;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

/**
 * 서버 하나의 티켓 설정. 관리 홈페이지에서 고치고 {@code TicketConfigs}가 저장합니다.
 *
 * @param buttons        안내문에 붙는 버튼 (화면 순서대로, 최대 {@link #MAX_BUTTONS}개)
 * @param categoryId     티켓 채널을 만들 카테고리. null이면 카테고리 없이 만듦
 * @param logChannelId   대화 기록 스레드를 만들 채널. null이면 기록하지 않음
 * @param creatorRoleIds 티켓을 만들 수 있는 최소한의 역할. 이보다 높은 역할도 만들 수 있고({@link TicketAccess#outranksCreators}), 비어 있으면 모두 만들 수 있음
 * @param staffRoleIds   모든 티켓을 보고 닫을 수 있는 담당 역할
 * @param panel          올려 둔 안내문. 올린 적이 없으면 null
 */
public record TicketConfig(boolean enabled, String panelTitle, String panelDescription, List<TicketButton> buttons,
                           @Nullable Long categoryId, @Nullable Long logChannelId,
                           Set<Long> creatorRoleIds, Set<Long> staffRoleIds, @Nullable Panel panel) {

    /** Discord의 버튼 한 줄에 들어가는 수 */
    public static final int MAX_BUTTONS = 5;
    public static final int MAX_LABEL_LENGTH = 80;
    public static final int MAX_TITLE_LENGTH = 256;
    /** 안내문 본문의 최대 길이. 버튼 5개까지 모두 채워도 대시보드 요청 크기(64KB)를 넘지 않아야 함 */
    public static final int MAX_TEXT_LENGTH = 2000;
    public static final int MAX_ROLES = 20;
    public static final int MAX_MENTION_ROLES = 10;

    /** 안내문을 올린 곳 */
    public record Panel(long channelId, long messageId) {
    }

    public TicketConfig {
        buttons = List.copyOf(buttons);
        creatorRoleIds = Set.copyOf(creatorRoleIds);
        staffRoleIds = Set.copyOf(staffRoleIds);
    }

    /** 한 번도 저장하지 않은 서버의 설정. 꺼져 있고, 화면에서 고치기 시작할 예시 문구만 들어 있음 */
    public static TicketConfig defaults() {
        return new TicketConfig(false, "문의하기",
                "도움이 필요하면 아래 버튼을 눌러 주세요.\n나와 담당자만 볼 수 있는 채널이 열려요.",
                List.of(new TicketButton(TicketButton.NEW, true, "문의하기", "📩", "티켓이 열렸어요",
                        "문의할 내용을 남겨 주세요. 담당자가 확인하고 답변할게요.", Set.of(), null)),
                null, null, Set.of(), Set.of(), null);
    }

    public @Nullable TicketButton button(long id) {
        return buttons.stream().filter(button -> button.id() == id && id != TicketButton.NEW).findFirst().orElse(null);
    }

    /** 예전 안내문의 버튼에 이어진 버튼 */
    public @Nullable TicketButton legacyButton(String type) {
        return buttons.stream().filter(button -> type.equals(button.legacyType())).findFirst().orElse(null);
    }

    /** 고른 역할을 직접 가졌는지만 본다. 더 높은 역할까지 보는 것은 {@link TicketAccess#denial} */
    public boolean canCreate(Collection<Long> memberRoleIds) {
        return creatorRoleIds.isEmpty() || !Collections.disjoint(creatorRoleIds, memberRoleIds);
    }

    public TicketConfig withPanel(@Nullable Panel panel) {
        return new TicketConfig(enabled, panelTitle, panelDescription, buttons, categoryId, logChannelId,
                creatorRoleIds, staffRoleIds, panel);
    }
}
