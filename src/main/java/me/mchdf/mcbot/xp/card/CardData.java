package me.mchdf.mcbot.xp.card;

import org.jetbrains.annotations.Nullable;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * 카드 한 장에 들어가는 값. 테마와 상관없이 같습니다.
 *
 * @param displayName 표시 이름 (서버 별명 · 전역 이름)
 * @param username    사용자명("@" 없이). 모르면 null
 * @param level       현재 레벨 (1 이상)
 * @param xp          현재 레벨에서 모은 XP
 * @param required    다음 레벨까지 필요한 XP (1 이상)
 * @param rank        순위. 모르면 0 이하
 * @param accent      강조 색
 * @param avatar      프로필 사진. 없으면 머리글자를 그립니다.
 * @param banner      프로필 배너. 없을 수 있고, 쓰는 테마만 씁니다.
 * @param recentXp    최근 7일 동안 날마다 얻은 XP (가장 오래된 날 → 오늘, 길이 7). 기록이 없으면 null
 * @param todayIndex  오늘의 요일 (0 = 월 … 6 = 일)
 * @param decor       Discord 프로필 꾸미기(아바타 장식 · 이름표 · 이름 스타일). 없을 수 있고, 쓰는 테마만 씁니다.
 */
public record CardData(
        String displayName,
        @Nullable String username,
        int level,
        int xp,
        int required,
        int rank,
        Color accent,
        @Nullable BufferedImage avatar,
        @Nullable BufferedImage banner,
        @Nullable int[] recentXp,
        int todayIndex,
        @Nullable ProfileDecor decor
) {

    /** 프로필 꾸미기가 없는 카드 */
    public CardData(String displayName, @Nullable String username, int level, int xp, int required, int rank, Color accent,
                    @Nullable BufferedImage avatar, @Nullable BufferedImage banner, @Nullable int[] recentXp, int todayIndex) {
        this(displayName, username, level, xp, required, rank, accent, avatar, banner, recentXp, todayIndex, null);
    }

    public CardData {
        level = Math.max(1, level);
        required = Math.max(1, required);
        xp = Math.max(0, xp);
    }

    /** 진행도 0.0 ~ 1.0 */
    public double progress() {
        return Math.min(1.0, (double) xp / required);
    }

    /** "62%" */
    public String percentText() {
        return Math.round(progress() * 100) + "%";
    }

    /** 다음 레벨까지 남은 XP */
    public int remaining() {
        return Math.max(0, required - xp);
    }

    /** "#3". 순위를 모르면 "#?" */
    public String rankText() {
        return rank > 0 ? "#" + rank : "#?";
    }

    /** "@skywhale". 사용자명을 모르면 빈 문자열 */
    public String handle() {
        return username == null || username.isBlank() ? "" : "@" + username;
    }

    /** 아바타가 없을 때 그릴 머리글자 */
    public String initial() {
        String name = displayName == null ? "" : displayName.strip();
        if (name.isEmpty()) {
            return "?";
        }
        return new String(Character.toChars(name.codePointAt(0))).toUpperCase(Locale.ROOT);
    }

    public CardData withAccent(Color newAccent) {
        return new CardData(displayName, username, level, xp, required, rank, newAccent, avatar, banner, recentXp, todayIndex, decor);
    }

    public CardData withRank(int newRank) {
        return new CardData(displayName, username, level, xp, required, newRank, accent, avatar, banner, recentXp, todayIndex, decor);
    }

    public CardData withDecor(@Nullable ProfileDecor newDecor) {
        return new CardData(displayName, username, level, xp, required, rank, accent, avatar, banner, recentXp, todayIndex, newDecor);
    }

    /** 1240 → "1,240" */
    public static String number(long value) {
        return NumberFormat.getIntegerInstance(Locale.US).format(value);
    }
}
