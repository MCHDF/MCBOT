package me.mchdf.mcbot.database.query;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import me.mchdf.mcbot.log.LogCategory;
import me.mchdf.mcbot.log.LogEvent;

class LogConfigsTest {

    @Test
    void eventsRoundTrip() {
        for (LogCategory category : LogCategory.values()) {
            Set<LogEvent> events = EnumSet.copyOf(category.events());
            assertEquals(events, LogConfigs.parseEvents(category, LogConfigs.formatEvents(events)));
        }
    }

    @Test
    void parseIgnoresUnknownOtherCategoryAndBlank() {
        assertEquals(Set.of(LogEvent.MESSAGE_DELETE, LogEvent.MESSAGE_UPDATE),
                LogConfigs.parseEvents(LogCategory.MESSAGE, " message_delete, unknown,member_join,,message_update "));
        assertTrue(LogConfigs.parseEvents(LogCategory.VOICE, null).isEmpty());
        assertTrue(LogConfigs.parseEvents(LogCategory.VOICE, " ").isEmpty());
    }
}
