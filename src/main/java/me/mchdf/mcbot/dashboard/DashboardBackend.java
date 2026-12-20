package me.mchdf.mcbot.dashboard;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/**
 * 대시보드 API가 하는 일. HTTP 처리({@link DashboardApi})와 봇 내부 동작({@link DashboardService})을 나눕니다.
 * <p>
 * 길드를 다루는 모든 메서드는 {@code userId}가 그 길드의 소유자인지 직접 확인합니다.
 */
public interface DashboardBackend {

    /** 봇 이름 · 프로필 사진 · 초대 주소 · 서버 수 (로그인 없이도 보여 주는 정보) */
    JsonObject meta() throws ApiException;

    /** 봇이 들어가 있는 길드 중 이 사용자가 소유한 길드 */
    JsonArray ownedGuilds(long userId) throws ApiException;

    /** 길드 개요 · 채널 목록 · 현재 설정 */
    JsonObject guild(long guildId, long userId) throws ApiException;

    /** 로그 설정을 저장하고 바뀐 설정을 돌려줍니다. */
    JsonObject updateLog(long guildId, long userId, JsonObject body) throws ApiException;

    /** 멤버 카운트 채널을 지정 · 변경 · 해제하고 바뀐 설정을 돌려줍니다. */
    JsonObject updateCountChannel(long guildId, long userId, JsonObject body) throws ApiException;

    /** /info 타인 조회 허용 여부를 저장하고 바뀐 설정을 돌려줍니다. */
    JsonObject updateInfoOthers(long guildId, long userId, JsonObject body) throws ApiException;
}
