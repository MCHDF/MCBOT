package me.mchdf.mcbot.commands;

import net.dv8tion.jda.api.entities.Guild;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GuildInfoTest {

    @Test
    void subtitleShowsCreationDateAndOwner() {
        OffsetDateTime created = OffsetDateTime.of(2026, 3, 14, 3, 0, 0, 0, ZoneOffset.UTC);
        assertEquals("2026년 3월 14일 개설 · 소유자 하늘고래", GuildInfo.subtitle(created, "하늘고래"));
    }

    @Test
    void subtitleOmitsOwnerWhenUnknown() {
        OffsetDateTime created = OffsetDateTime.of(2026, 3, 14, 3, 0, 0, 0, ZoneOffset.UTC);
        assertEquals("2026년 3월 14일 개설", GuildInfo.subtitle(created, null));
        assertEquals("2026년 3월 14일 개설", GuildInfo.subtitle(created, " "));
    }

    @Test
    void subtitleUsesKoreanDate() {
        // UTC로는 3월 13일 저녁이지만 한국 시간으로는 14일
        OffsetDateTime created = OffsetDateTime.of(2026, 3, 13, 20, 0, 0, 0, ZoneOffset.UTC);
        assertEquals("2026년 3월 14일 개설", GuildInfo.subtitle(created, null));
    }

    @Test
    void countsLineListsRolesEmojisAndStickers() {
        assertEquals("**역할** 18개 · **이모지** 42 / 300 · **스티커** 6개", GuildInfo.countsLine(18, 42, 300, 6));
    }

    @Test
    void boostLineShowsRemainingToNextLevel() {
        assertEquals("**부스트** 0회 · 레벨 1까지 2회", GuildInfo.boostLine(0, 0));
        assertEquals("**부스트** 9회 · 레벨 3까지 5회", GuildInfo.boostLine(9, 2));
    }

    @Test
    void boostLineAtTopLevelOrAlreadyEnough() {
        assertEquals("**부스트** 20회 · 최고 레벨", GuildInfo.boostLine(20, 3));
        // 횟수는 이미 채웠는데 레벨이 아직 안 오른 경우에는 남은 횟수를 지어내지 않는다.
        assertEquals("**부스트** 7회", GuildInfo.boostLine(7, 1));
    }

    @Test
    void verificationLabelIsKorean() {
        assertEquals("보통", GuildInfo.verificationLabel(Guild.VerificationLevel.MEDIUM));
        assertEquals("알 수 없음", GuildInfo.verificationLabel(Guild.VerificationLevel.UNKNOWN));
    }
}
