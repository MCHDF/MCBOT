package me.mchdf.mcbot.dashboard;

import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/**
 * 대시보드 API가 하는 일. HTTP 처리({@link DashboardApi})와 봇 내부 동작({@link DashboardService})을 나눕니다.
 * <p>
 * 길드를 다루는 모든 메서드는 {@code userId}가 그 길드의 설정을 바꿀 수 있는지 직접 확인합니다.
 * XP 카드를 다루는 메서드는 서버와 상관없이 {@code userId} 자신의 카드만 다룹니다.
 */
public interface DashboardBackend {

    /** 봇 이름 · 프로필 사진 · 초대 주소 · 서버 수 (로그인 없이도 보여 주는 정보) */
    JsonObject meta() throws ApiException;

    /**
     * 봇이 들어가 있는 길드 중 이 사용자가 소유했거나, 관리자이거나, 접근을 허락받은 길드
     *
     * @param administratorOf 관리자인지 확인해 볼 길드. 여기에 없는 길드는 관리자여도 빠질 수 있습니다.
     */
    JsonArray managedGuilds(long userId, Set<Long> administratorOf) throws ApiException;

    /** 길드 개요 · 채널 목록 · 현재 설정 */
    JsonObject guild(long guildId, long userId) throws ApiException;

    /** 로그 설정을 저장하고 바뀐 설정을 돌려줍니다. */
    JsonObject updateLog(long guildId, long userId, JsonObject body) throws ApiException;

    /** 멤버 카운트 채널을 지정 · 변경 · 해제하고 바뀐 설정을 돌려줍니다. */
    JsonObject updateCountChannel(long guildId, long userId, JsonObject body) throws ApiException;

    /** /info 타인 조회 허용 여부를 저장하고 바뀐 설정을 돌려줍니다. */
    JsonObject updateInfoOthers(long guildId, long userId, JsonObject body) throws ApiException;

    /** 티켓 설정 · 올려 둔 안내문 · 고를 수 있는 역할 */
    JsonObject ticket(long guildId, long userId) throws ApiException;

    /** 티켓 설정을 저장하고 올려 둔 안내문을 고친 뒤, 바뀐 값을 돌려줍니다. */
    JsonObject updateTicket(long guildId, long userId, JsonObject body) throws ApiException;

    /** 저장된 설정으로 티켓 안내문을 채널에 올립니다. 전에 올린 안내문은 지웁니다. */
    JsonObject postTicketPanel(long guildId, long userId, JsonObject body) throws ApiException;

    /** 아무 권한도 없는 새 역할을 만들어 돌려줍니다. */
    JsonObject createRole(long guildId, long userId, JsonObject body) throws ApiException;

    /** 대시보드 접근을 허락한 역할 · 유저와 고를 수 있는 역할 (소유자만) */
    JsonObject access(long guildId, long userId) throws ApiException;

    /** 대시보드 접근을 허락할 역할 · 유저를 저장하고 바뀐 값을 돌려줍니다. (소유자만) */
    JsonObject updateAccess(long guildId, long userId, JsonObject body) throws ApiException;

    /** 접근을 허락할 멤버 검색 (소유자만) */
    JsonArray searchMembers(long guildId, long userId, @Nullable String query) throws ApiException;

    /** 이 사용자의 XP 카드 설정 · 레벨 · 고를 수 있는 테마 */
    JsonObject card(long userId) throws ApiException;

    /** XP 카드의 테마 · 강조 색 · 배경을 저장하고 바뀐 설정을 돌려줍니다. */
    JsonObject updateCard(long userId, JsonObject body) throws ApiException;

    /**
     * 고른 모양으로 그린 XP 카드(PNG). 저장하지는 않습니다.
     * 값은 주소에 적힌 글자 그대로이고, null이면 저장된 값을 씁니다.
     */
    byte[] cardPreview(long userId, @Nullable String theme, @Nullable String accent, @Nullable String banner) throws ApiException;
}
