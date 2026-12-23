package me.mchdf.mcbot.ticket;

import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.ISnowflake;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** 누른 버튼이 어떤 티켓인지, 그 멤버가 티켓을 만들거나 닫을 수 있는지 판단한다. */
public final class TicketAccess {

    /** "정말 만들까요?"에서 "네" 버튼. 뒤에 {@link TicketButton#id()}가 붙는다. */
    public static final String CONFIRM_PREFIX = "ticket:confirm:";
    /** 티켓이 한 서버 전용이던 때 올린 안내문의 버튼과 {@link TicketButton#legacyType()} */
    private static final Map<String, String> LEGACY_TYPES = Map.of(
            "btn:manage:ticket-support", "SUPPORT",
            "btn:manage:ticket-hansei", "HANSEI",
            "btn:manage:ticket-chat", "GAME_CHAT",
            "btn:manage:ticket-serve", "SERVE");

    private TicketAccess() {
    }

    /** 안내문의 버튼(예전 안내문 포함)인지 */
    public static boolean isOpenButton(@NotNull String componentId) {
        return componentId.startsWith(TicketPanels.OPEN_PREFIX) || LEGACY_TYPES.containsKey(componentId);
    }

    /** @return 안내문의 버튼이나 "네" 버튼이 가리키는 설정의 버튼. 그 서버에 없는 버튼이면 null */
    public static @Nullable TicketButton find(@NotNull TicketConfig config, @NotNull String componentId) {
        String legacyType = LEGACY_TYPES.get(componentId);
        return legacyType != null ? config.legacyButton(legacyType) : config.button(buttonId(componentId));
    }

    /** @return 버튼 번호. 티켓 버튼의 ID가 아니면 {@link TicketButton#NEW} */
    static long buttonId(@NotNull String componentId) {
        for (String prefix : List.of(TicketPanels.OPEN_PREFIX, CONFIRM_PREFIX)) {
            if (componentId.startsWith(prefix)) {
                try {
                    return Long.parseLong(componentId.substring(prefix.length()));
                } catch (NumberFormatException e) {
                    return TicketButton.NEW;
                }
            }
        }
        return TicketButton.NEW;
    }

    /**
     * 꺼진 버튼은 눌리지 않지만, 봇이 고치지 못하는 예전 안내문이나 미리 띄워 둔 확인 창에서는 누를 수 있다.
     *
     * @param button {@link #find}의 결과
     * @return 그 버튼으로 티켓을 만들 수 없는 이유. 만들 수 있으면 null
     */
    public static @Nullable String buttonDenial(@Nullable TicketButton button, @NotNull String componentId) {
        if (button == null) {
            return missingButton(componentId);
        }
        return button.enabled() ? null : "지금은 받지 않는 티켓입니다.";
    }

    static @NotNull String missingButton(@NotNull String componentId) {
        return LEGACY_TYPES.containsKey(componentId)
                ? "더 이상 쓰지 않는 버튼입니다. 새로 올라온 티켓 안내문을 이용해 주세요."
                : "없어진 버튼입니다. 새로 올라온 티켓 안내문을 이용해 주세요.";
    }

    /**
     * @param config 읽지 못했으면 null
     * @return 티켓을 만들 수 없는 이유. 만들 수 있으면 null
     */
    public static @Nullable String denial(@Nullable TicketConfig config, @NotNull Member member) {
        return denial(config, member.getGuild().getIdLong(), roleIds(member), config != null && outranksCreators(config, member));
    }

    /**
     * @param guildId  모든 멤버가 가진 @everyone 역할의 ID이기도 하다
     * @param outranks {@link #outranksCreators}
     */
    static @Nullable String denial(@Nullable TicketConfig config, long guildId, @NotNull Collection<Long> memberRoleIds, boolean outranks) {
        if (config == null) {
            return "티켓 설정을 읽지 못했습니다. 잠시 후에 다시 시도해 주세요.";
        }
        if (!config.enabled()) {
            return "이 서버는 지금 티켓을 받지 않습니다.";
        }
        if (!outranks && !config.canCreate(memberRoleIds) && !config.canCreate(List.of(guildId))) {
            return "티켓을 만들 수 있는 역할이 아닙니다. 필요한 역할: " + config.creatorRoleIds().stream().sorted()
                    .map(roleId -> "<@&" + roleId + ">").collect(Collectors.joining(", ")) + " (또는 그보다 높은 역할)";
        }
        return null;
    }

    /**
     * 만들 수 있는 역할로 고른 것은 최소한의 역할이다. 서버의 역할 순서에서 그중 가장 낮은 것보다 위에 있는 역할을 가졌거나,
     * 서버 소유자 · 관리자이면 그 역할이 없어도 티켓을 만들 수 있다.
     */
    static boolean outranksCreators(@NotNull TicketConfig config, @NotNull Member member) {
        // 소유자는 모든 권한을 가진 것으로 나온다.
        if (member.hasPermission(Permission.ADMINISTRATOR)) {
            return true;
        }
        // 삭제된 역할은 순서를 알 수 없으므로 기준이 되지 않는다.
        Optional<Role> lowest = config.creatorRoleIds().stream()
                .map(member.getGuild()::getRoleById).filter(Objects::nonNull).min(Comparator.naturalOrder());
        return lowest.isPresent() && member.getRoles().stream().anyMatch(role -> role.compareTo(lowest.get()) > 0);
    }

    /**
     * @param moderator 멤버를 타임아웃할 수 있는 운영진인지
     * @param config    읽지 못했으면 null
     * @param buttonId  티켓을 연 버튼. 버튼이 지워졌으면 운영진과 담당 역할만 닫을 수 있다
     */
    static boolean canClose(boolean moderator, @NotNull Collection<Long> memberRoleIds, @Nullable TicketConfig config, @Nullable Long buttonId) {
        if (moderator || config == null) {
            return moderator;
        }
        if (!Collections.disjoint(config.staffRoleIds(), memberRoleIds)) {
            return true;
        }
        TicketButton button = buttonId == null ? null : config.button(buttonId);
        return button != null && !Collections.disjoint(button.mentionRoleIds(), memberRoleIds);
    }

    public static @NotNull List<Long> roleIds(@NotNull Member member) {
        return member.getRoles().stream().map(ISnowflake::getIdLong).toList();
    }
}
