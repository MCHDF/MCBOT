package me.mchdf.mcbot.log;

import org.jetbrains.annotations.Nullable;

/**
 * 기록할 수 있는 로그 이벤트.
 * <p>
 * {@link #key}는 DB({@code guild_log_categories.events})와 선택 메뉴 값에 쓰이므로 바꾸지 않습니다.
 */
public enum LogEvent {
    MESSAGE_DELETE(LogCategory.MESSAGE, "message_delete", "메시지 삭제", "삭제", "내용 · 작성자"),
    MESSAGE_UPDATE(LogCategory.MESSAGE, "message_update", "메시지 수정", "수정", "수정 전후 비교"),
    MESSAGE_BULK_DELETE(LogCategory.MESSAGE, "message_bulk_delete", "대량 삭제", "대량 삭제", "삭제된 개수 · 전체 내용"),
    MEMBER_JOIN(LogCategory.MEMBER, "member_join", "멤버 입장", "입장", "몇 번째 멤버 · 계정 생성일"),
    MEMBER_LEAVE(LogCategory.MEMBER, "member_leave", "멤버 퇴장", "퇴장", "서버 가입일"),
    VOICE_JOIN(LogCategory.VOICE, "voice_join", "음성 채널 입장", "입장", "들어간 채널"),
    VOICE_LEAVE(LogCategory.VOICE, "voice_leave", "음성 채널 퇴장", "퇴장", "나간 채널"),
    VOICE_MOVE(LogCategory.VOICE, "voice_move", "채널 이동", "채널 이동", "이전 채널 → 이후 채널");

    public final LogCategory category;
    public final String key;
    /** 세부 설정에 표시하는 이름 */
    public final String label;
    /** 패널 요약 줄에 표시하는 짧은 이름 */
    public final String shortLabel;
    public final String description;

    LogEvent(LogCategory category, String key, String label, String shortLabel, String description) {
        this.category = category;
        this.key = key;
        this.label = label;
        this.shortLabel = shortLabel;
        this.description = description;
    }

    public static @Nullable LogEvent fromKey(@Nullable String key) {
        for (LogEvent event : values()) {
            if (event.key.equals(key)) return event;
        }
        return null;
    }
}
