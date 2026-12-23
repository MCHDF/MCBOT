package me.mchdf.mcbot.ticket;

import java.util.ArrayList;
import java.util.List;

import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.sticker.StickerItem;
import net.dv8tion.jda.api.utils.SplitUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** 티켓 메시지를 기록용 스레드에 올릴 글로 바꾼다. */
final class TicketTranscript {

    /** 띄어쓰기도 없는 긴 글은 한도에서 자르되, 이모지처럼 두 글자로 된 문자의 가운데는 피한다. */
    private static final SplitUtil.Strategy ANYWHERE = (text, offset, limit) -> {
        int end = offset + limit;
        return Character.isHighSurrogate(text.charAt(end - 1)) ? end - 1 : end;
    };

    private TicketTranscript() {
    }

    static @NotNull List<String> render(@NotNull Message message, @Nullable Member member) {
        StringBuilder content = new StringBuilder(message.getContentDisplay());
        for (StickerItem sticker : message.getStickers()) {
            if (!content.isEmpty()) {
                content.append('\n');
            }
            content.append("[스티커] ").append(sticker.getName());
        }
        return render(displayName(message.getAuthor(), member), content.toString());
    }

    /** 이름을 붙이면 메시지 길이 한도를 넘을 수 있으므로, 넘으면 여러 개로 나눈다. */
    static @NotNull List<String> render(@NotNull String name, @NotNull String content) {
        List<String> parts = new ArrayList<>(SplitUtil.split("**" + name + "**: " + content, Message.MAX_CONTENT_LENGTH,
                notTooEarly(SplitUtil.Strategy.NEWLINE), notTooEarly(SplitUtil.Strategy.WHITESPACE), ANYWHERE));
        // Discord는 공백뿐인 메시지를 거절한다.
        parts.removeIf(String::isBlank);
        return parts;
    }

    /** 앞쪽에서 끊으면 이름만 있는 메시지처럼 짧은 조각이 생기므로, 한도의 절반을 넘긴 위치에서만 끊는다. */
    private static SplitUtil.Strategy notTooEarly(SplitUtil.Strategy strategy) {
        return (text, offset, limit) -> {
            int end = strategy.apply(text, offset, limit);
            return end - offset >= limit / 2 ? end : -1;
        };
    }

    private static String displayName(User user, @Nullable Member member) {
        return member != null && member.getNickname() != null ? member.getNickname() : user.getName();
    }
}
