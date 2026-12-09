package me.mchdf.mcbot.log;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import me.mchdf.mcbot.log.LogConfig.CategorySettings;

class LogConfigTest {

    @Test
    void keysAreUniqueAndEveryEventBelongsToItsCategory() {
        Set<String> keys = new HashSet<>();
        for (LogCategory category : LogCategory.values()) {
            assertTrue(keys.add(category.key));
            assertEquals(category, LogCategory.fromKey(category.key));
            assertFalse(category.events().isEmpty(), category.key + " 카테고리에 이벤트가 없음");
        }
        for (LogEvent event : LogEvent.values()) {
            assertTrue(keys.add(event.key), "중복 키: " + event.key);
            assertEquals(event, LogEvent.fromKey(event.key));
            assertTrue(event.category.events().contains(event));
        }
        assertNull(LogCategory.fromKey("unknown"));
        assertNull(LogEvent.fromKey(null));
    }

    @Test
    void defaultsAreOffAndRecordEveryEvent() {
        LogConfig config = LogConfig.defaults();

        assertEquals(0, config.enabledCount());
        assertNull(config.defaultChannelId());
        for (LogCategory category : LogCategory.values()) {
            CategorySettings settings = config.get(category);
            assertFalse(settings.enabled());
            assertEquals(Set.copyOf(category.events()), settings.events());
            assertNull(config.channelIdFor(category));
            // 봇 무시를 끌 수 없는 카테고리는 항상 켜져 있음
            assertEquals(!category.botsToggleable, settings.ignoreBots());
        }
    }

    @Test
    void categoryChannelFallsBackToDefaultOnlyWhenEnabled() {
        LogConfig config = LogConfig.defaults()
                .withDefaultChannel(100L)
                .with(LogCategory.MESSAGE, LogConfig.defaults().get(LogCategory.MESSAGE).withEnabled(true).withChannel(10L))
                .with(LogCategory.MEMBER, LogConfig.defaults().get(LogCategory.MEMBER).withEnabled(true));

        assertEquals(2, config.enabledCount());
        assertEquals(10L, config.channelIdFor(LogCategory.MESSAGE));
        assertEquals(100L, config.channelIdFor(LogCategory.MEMBER));
        assertNull(config.channelIdFor(LogCategory.VOICE));
    }

    @Test
    void withoutChannelClearsDefaultCategoryAndExclusions() {
        CategorySettings message = LogConfig.defaults().get(LogCategory.MESSAGE)
                .withEnabled(true).withChannel(10L).withExcludedChannels(List.of(10L, 20L));
        LogConfig config = LogConfig.defaults().withDefaultChannel(10L).with(LogCategory.MESSAGE, message);

        assertTrue(config.isUsing(10L));
        assertTrue(config.isUsing(20L));
        assertFalse(config.isUsing(30L));

        LogConfig cleaned = config.withoutChannel(10L);
        assertNull(cleaned.defaultChannelId());
        assertNull(cleaned.get(LogCategory.MESSAGE).channelId());
        assertEquals(Set.of(20L), cleaned.get(LogCategory.MESSAGE).excludedChannels());
        assertTrue(cleaned.get(LogCategory.MESSAGE).enabled());
        assertFalse(cleaned.isUsing(10L));
    }

    @Test
    void equalityIsByValueSoDraftsCanBeCompared() {
        LogConfig a = LogConfig.defaults().withDefaultChannel(1L);
        LogConfig b = LogConfig.defaults().withDefaultChannel(1L);
        assertEquals(a, b);

        LogConfig changed = a.with(LogCategory.VOICE, a.get(LogCategory.VOICE).withIgnoreBots(true));
        assertNotEquals(a, changed);
        assertEquals(a, changed.with(LogCategory.VOICE, a.get(LogCategory.VOICE)));
    }

    @Test
    void exclusionChecksThreadParent() {
        CategorySettings settings = LogConfig.defaults().get(LogCategory.MESSAGE).withExcludedChannels(List.of(5L));

        assertTrue(settings.isExcluded(5L, null));
        assertTrue(settings.isExcluded(99L, 5L));
        assertFalse(settings.isExcluded(99L, null));
        assertFalse(settings.isExcluded(99L, 6L));
    }

    @Test
    void settingsAreImmutable() {
        LogConfig config = LogConfig.defaults();
        assertThrows(UnsupportedOperationException.class, () -> config.categories().put(LogCategory.MESSAGE, null));
        assertThrows(UnsupportedOperationException.class, () -> config.get(LogCategory.MESSAGE).events().clear());
        assertEquals(LogCategory.values().length, new LogConfig(null, Map.of()).categories().size());
    }
}
