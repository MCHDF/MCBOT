package me.mchdf.mcbot.ticket;

import java.time.LocalDate;

import net.dv8tion.jda.api.entities.channel.Channel;
import org.jetbrains.annotations.NotNull;

/** 티켓 채널과 기록용 스레드의 이름. Discord의 길이 제한에 맞게 버튼 이름과 유저 이름을 줄인다. */
final class TicketNames {

    private TicketNames() {
    }

    static @NotNull String channel(@NotNull String label, @NotNull String userName) {
        return fit(label, userName, "");
    }

    /** 유저 ID는 나중에 기록을 찾는 단서이므로 잘리지 않게 한다. */
    static @NotNull String thread(@NotNull String label, @NotNull String displayName, @NotNull LocalDate date, @NotNull String userId) {
        return fit(label, displayName, "-" + date + "-" + userId);
    }

    /** 버튼 이름부터 줄이고, 그래도 넘치면(이름이 절반보다 길면) 유저 이름도 줄인다. */
    private static String fit(String label, String name, String suffix) {
        int room = Channel.MAX_NAME_LENGTH - suffix.length() - 1;
        String shortLabel = cut(label, Math.max(room - name.length(), room / 2));
        return shortLabel + "-" + cut(name, room - shortLabel.length()) + suffix;
    }

    private static String cut(String text, int max) {
        if (text.length() <= max) {
            return text;
        }
        // 이모지 한가운데를 자르지 않는다.
        return text.substring(0, Character.isHighSurrogate(text.charAt(max - 1)) ? max - 1 : max);
    }
}
