package me.mchdf.mcbot.log;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

/**
 * 길드 한 곳의 로그 설정 (불변).
 * <p>
 * 바꿀 때는 {@code with...} 메서드로 새 객체를 만듭니다. 모든 카테고리 설정을 항상 담고 있습니다.
 *
 * @param defaultChannelId 카테고리에 채널이 없을 때 쓰는 기본 로그 채널
 */
public record LogConfig(@Nullable Long defaultChannelId, Map<LogCategory, CategorySettings> categories) {

    public LogConfig {
        Map<LogCategory, CategorySettings> copy = new EnumMap<>(LogCategory.class);
        for (LogCategory category : LogCategory.values()) {
            CategorySettings settings = categories.get(category);
            copy.put(category, settings != null ? settings : CategorySettings.defaults(category));
        }
        categories = Collections.unmodifiableMap(copy);
    }

    /** 아무것도 켜지지 않은 기본 설정 */
    public static LogConfig defaults() {
        return new LogConfig(null, Map.of());
    }

    public CategorySettings get(LogCategory category) {
        return categories.get(category);
    }

    public LogConfig withDefaultChannel(@Nullable Long channelId) {
        return new LogConfig(channelId, categories);
    }

    public LogConfig with(LogCategory category, CategorySettings settings) {
        Map<LogCategory, CategorySettings> copy = new EnumMap<>(categories);
        copy.put(category, settings);
        return new LogConfig(defaultChannelId, copy);
    }

    public int enabledCount() {
        return (int) categories.values().stream().filter(CategorySettings::enabled).count();
    }

    /** 카테고리가 실제로 기록할 채널. 꺼져 있거나 채널이 정해지지 않았으면 null */
    public @Nullable Long channelIdFor(LogCategory category) {
        CategorySettings settings = get(category);
        if (!settings.enabled()) {
            return null;
        }
        return settings.channelId() != null ? settings.channelId() : defaultChannelId;
    }

    /** 이 채널을 기본 채널 · 카테고리 채널 · 제외 채널 중 어디에든 쓰고 있는지 */
    public boolean isUsing(long channelId) {
        if (Objects.equals(defaultChannelId, channelId)) {
            return true;
        }
        return categories.values().stream().anyMatch(settings ->
                Objects.equals(settings.channelId(), channelId) || settings.excludedChannels().contains(channelId));
    }

    /**
     * 삭제된 채널을 설정에서 뺍니다. 카테고리 채널이었다면 기본 채널을 쓰게 됩니다.
     */
    public LogConfig withoutChannel(long channelId) {
        Map<LogCategory, CategorySettings> copy = new EnumMap<>(LogCategory.class);
        categories.forEach((category, settings) -> {
            CategorySettings updated = settings;
            if (Objects.equals(settings.channelId(), channelId)) {
                updated = updated.withChannel(null);
            }
            if (settings.excludedChannels().contains(channelId)) {
                Set<Long> excluded = new LinkedHashSet<>(settings.excludedChannels());
                excluded.remove(channelId);
                updated = updated.withExcludedChannels(excluded);
            }
            copy.put(category, updated);
        });
        return new LogConfig(Objects.equals(defaultChannelId, channelId) ? null : defaultChannelId, copy);
    }

    /**
     * 카테고리 하나의 설정 (불변).
     *
     * @param channelId        로그 채널, null이면 기본 로그 채널
     * @param events           기록할 이벤트
     * @param excludedChannels 기록하지 않을 채널 (스레드는 상위 채널로도 판단)
     * @param ignoreBots       봇의 활동을 기록하지 않음
     */
    public record CategorySettings(boolean enabled, @Nullable Long channelId, Set<LogEvent> events,
                                   Set<Long> excludedChannels, boolean ignoreBots) {

        public CategorySettings {
            EnumSet<LogEvent> eventCopy = EnumSet.noneOf(LogEvent.class);
            eventCopy.addAll(events);
            events = Collections.unmodifiableSet(eventCopy);
            excludedChannels = Collections.unmodifiableSet(new LinkedHashSet<>(excludedChannels));
        }

        /** 꺼져 있고, 카테고리의 모든 이벤트를 기록하는 설정 */
        public static CategorySettings defaults(LogCategory category) {
            return new CategorySettings(false, null, Set.copyOf(category.events()), Set.of(), !category.botsToggleable);
        }

        public CategorySettings withEnabled(boolean enabled) {
            return new CategorySettings(enabled, channelId, events, excludedChannels, ignoreBots);
        }

        public CategorySettings withChannel(@Nullable Long channelId) {
            return new CategorySettings(enabled, channelId, events, excludedChannels, ignoreBots);
        }

        public CategorySettings withEvents(Collection<LogEvent> events) {
            return new CategorySettings(enabled, channelId, Set.copyOf(events), excludedChannels, ignoreBots);
        }

        public CategorySettings withExcludedChannels(Collection<Long> excludedChannels) {
            return new CategorySettings(enabled, channelId, events, new LinkedHashSet<>(excludedChannels), ignoreBots);
        }

        public CategorySettings withIgnoreBots(boolean ignoreBots) {
            return new CategorySettings(enabled, channelId, events, excludedChannels, ignoreBots);
        }

        /** 채널(스레드라면 상위 채널 포함)이 제외 채널인지 */
        public boolean isExcluded(long channelId, @Nullable Long parentId) {
            return excludedChannels.contains(channelId) || (parentId != null && excludedChannels.contains(parentId));
        }
    }
}
