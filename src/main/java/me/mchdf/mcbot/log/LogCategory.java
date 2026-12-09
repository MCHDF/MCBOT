package me.mchdf.mcbot.log;

import java.awt.Color;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.channel.ChannelType;

/**
 * 로그 카테고리. 카테고리마다 켜짐 · 로그 채널 · 기록할 이벤트 · 제외 채널 · 봇 무시를 따로 설정합니다.
 * <p>
 * {@link #key}는 DB({@code guild_log_categories.category})와 컴포넌트 ID에 쓰이므로 바꾸지 않습니다.
 */
public enum LogCategory {
    MESSAGE("message", "메시지", new Color(0xF0B232),
            EnumSet.of(ChannelType.TEXT, ChannelType.NEWS, ChannelType.FORUM, ChannelType.MEDIA,
                    ChannelType.VOICE, ChannelType.STAGE),
            false, "봇 메시지 무시", "봇 메시지는 저장하지 않아서 항상 기록되지 않아요",
            Permission.MESSAGE_ATTACH_FILES),
    MEMBER("member", "멤버 입장·퇴장", new Color(0x23A55A),
            EnumSet.noneOf(ChannelType.class),
            true, "봇 무시", "봇 계정의 입장·퇴장은 기록하지 않아요"),
    VOICE("voice", "음성 채널", new Color(0x5865F2),
            EnumSet.of(ChannelType.VOICE, ChannelType.STAGE),
            true, "봇 무시", "음악 봇 같은 봇의 음성 채널 활동은 기록하지 않아요");

    public final String key;
    public final String label;
    public final Color color;
    /** 제외 채널로 고를 수 있는 채널 종류. 비어 있으면 제외 채널 설정이 없음 */
    private final Set<ChannelType> exclusionChannelTypes;
    /** 봇 무시를 켜고 끌 수 있는지 (메시지는 봇 메시지를 저장하지 않으므로 항상 무시) */
    public final boolean botsToggleable;
    public final String botsTitle;
    public final String botsHint;
    private final Set<Permission> permissions;

    LogCategory(String key, String label, Color color, Set<ChannelType> exclusionChannelTypes,
                boolean botsToggleable, String botsTitle, String botsHint, Permission... extra) {
        this.key = key;
        this.label = label;
        this.color = color;
        this.exclusionChannelTypes = exclusionChannelTypes;
        this.botsToggleable = botsToggleable;
        this.botsTitle = botsTitle;
        this.botsHint = botsHint;
        // 모든 로그 채널에 공통으로 필요한 권한 + 카테고리별 추가 권한
        this.permissions = EnumSet.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND, Permission.MESSAGE_EMBED_LINKS);
        this.permissions.addAll(Arrays.asList(extra));
    }

    public List<LogEvent> events() {
        return Arrays.stream(LogEvent.values()).filter(event -> event.category == this).toList();
    }

    public boolean supportsExclusions() {
        return !exclusionChannelTypes.isEmpty();
    }

    public Set<ChannelType> exclusionChannelTypes() {
        return exclusionChannelTypes.isEmpty() ? EnumSet.noneOf(ChannelType.class) : EnumSet.copyOf(exclusionChannelTypes);
    }

    /** 이 카테고리의 로그를 남기려면 봇이 로그 채널에서 가져야 하는 권한 */
    public Set<Permission> requiredPermissions() {
        return EnumSet.copyOf(permissions);
    }

    public static @Nullable LogCategory fromKey(@Nullable String key) {
        for (LogCategory category : values()) {
            if (category.key.equals(key)) return category;
        }
        return null;
    }
}
