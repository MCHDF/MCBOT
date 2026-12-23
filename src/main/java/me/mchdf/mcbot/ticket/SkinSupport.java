package me.mchdf.mcbot.ticket;

import java.util.Arrays;

import me.mchdf.mcbot.utils.Config;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 스킨 지원 티켓은 특정 서버에서만 받는다.
 * 받을 서버는 .env의 TICKET_SERVE_GUILD_IDS(쉼표로 구분)로 정한다. 항목이 없으면 ZBC 서버에서만 받고, 값을 비우면 어디서도 받지 않는다.
 */
public final class SkinSupport {

    public static final String UNAVAILABLE = "이 서버에서는 스킨 지원 문의를 받지 않습니다.";

    private SkinSupport() {
    }

    public static boolean isAvailableIn(@NotNull String guildId) {
        return isAvailableIn(guildId, Config.TICKET_SERVE_GUILD_IDS, Config.ZBC_GUILD_ID);
    }

    static boolean isAvailableIn(@NotNull String guildId, @Nullable String configured, @Nullable String fallback) {
        String ids = configured != null ? configured : fallback;
        return ids != null && Arrays.stream(ids.split(",")).map(String::strip).anyMatch(guildId::equals);
    }
}
