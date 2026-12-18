package me.mchdf.mcbot.guild;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import me.mchdf.mcbot.log.LogConfig;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuildDataTest {

    @Test
    void swearWordListIsSafeBeforeConfiguration() {
        GuildData data = new GuildData("guild-id");

        assertFalse(data.hasSwearList());
        assertFalse(data.containSwearWord("message"));
        assertEquals("", data.getSwearWord("message"));

        data.addSwearWords("bad");

        assertTrue(data.hasSwearList());
        assertTrue(data.containSwearWord("a bad message"));
        data.removeSwearWords("bad");
        assertFalse(data.hasSwearList());
    }

    @Test
    void spamWordListIsSafeBeforeConfiguration() {
        GuildData data = new GuildData("guild-id");

        assertFalse(data.hasSpamList());
        assertFalse(data.containsSpamWords("message"));

        data.addSpamWords("spam");

        assertTrue(data.hasSpamList());
        assertTrue(data.containsSpamWords("a spam message"));
    }

    @Test
    void settingWordListsCopiesInputAndRejectsNull() {
        GuildData data = new GuildData("guild-id");
        List<String> swearWords = new ArrayList<>(List.of("bad"));
        List<String> spamWords = new ArrayList<>(List.of("spam"));

        data.setSwearWords(swearWords);
        data.setSpamWords(spamWords);
        swearWords.clear();
        spamWords.clear();

        assertTrue(data.containSwearWord("bad"));
        assertTrue(data.containsSpamWords("spam"));
        assertThrows(NullPointerException.class, () -> data.setSwearWords(null));
        assertThrows(NullPointerException.class, () -> data.setSpamWords(null));
    }

    @Test
    void wordListGettersReturnImmutableSnapshotsIncludingWhenEmpty() {
        GuildData data = new GuildData("guild-id");

        List<String> swearWords = data.getSwearList();
        List<String> spamWords = data.getSpamList();
        assertTrue(swearWords.isEmpty());
        assertTrue(spamWords.isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> swearWords.add("bad"));
        assertThrows(UnsupportedOperationException.class, () -> spamWords.add("spam"));

        data.addSwearWords("bad");
        data.addSpamWords("spam");

        assertTrue(swearWords.isEmpty());
        assertTrue(spamWords.isEmpty());
        assertEquals(List.of("bad"), data.getSwearList());
        assertEquals(List.of("spam"), data.getSpamList());
    }

    @Test
    void logConfigStartsEmptyAndRejectsNull() {
        GuildData data = new GuildData("1");

        assertEquals(LogConfig.defaults(), data.getLogConfig());
        assertEquals(0, data.getLogConfig().enabledCount());
        assertThrows(NullPointerException.class, () -> data.setLogConfig(null));
    }

    @Test
    void countChannelNameUsesTitleAndSingleSpace() {
        GuildData data = new GuildData("guild-id");

        assertEquals("멤버 수 : 12", data.getCountChannelName(12));

        data.setCountChannelTitle("유저 수 : ");
        assertEquals("유저 수 : 34", data.getCountChannelName(34));

        data.setCountChannelTitle("  ");
        assertEquals("멤버 수 : 5", data.getCountChannelName(5));
    }
}
