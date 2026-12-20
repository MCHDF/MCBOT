package me.mchdf.mcbot.guild.card;

import org.jetbrains.annotations.Nullable;

import java.awt.image.BufferedImage;

/**
 * 서버 카드에 그릴 값.
 *
 * @param subtitle  이름 아래 한 줄 (개설일 · 소유자)
 * @param online    접속 중 인원. 알 수 없으면 null (칸을 그리지 않음)
 * @param boostTier 부스트 레벨. 0이면 알약을 그리지 않음
 * @param icon      서버 아이콘. 없으면 null (이름 첫 글자를 그림)
 * @param banner    서버 배너. 없으면 null (단색 배경)
 */
public record GuildCardData(String name, String subtitle, int members, @Nullable Integer online, int channels,
                            int boostTier, @Nullable BufferedImage icon, @Nullable BufferedImage banner) {

    /** 아이콘이 없을 때 대신 그리는 이름 첫 글자 */
    public String initial() {
        String trimmed = name == null ? "" : name.strip();
        return trimmed.isEmpty() ? "?" : new String(Character.toChars(trimmed.codePointAt(0)));
    }
}
