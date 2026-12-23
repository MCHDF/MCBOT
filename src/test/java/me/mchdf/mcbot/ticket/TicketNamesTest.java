package me.mchdf.mcbot.ticket;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TicketNamesTest {

    private static final LocalDate DATE = LocalDate.of(2026, 1, 2);
    private static final String USER_ID = "1234567890123456789";

    @Test
    void shortNamesAreKept() {
        assertEquals("일반 문의-byeol", TicketNames.channel("일반 문의", "byeol"));
        assertEquals("일반 문의-별빛-2026-01-02-" + USER_ID, TicketNames.thread("일반 문의", "별빛", DATE, USER_ID));
    }

    @Test
    void longLabelIsCutBeforeUserName() {
        String user = "u".repeat(32);
        assertEquals("가".repeat(67) + "-" + user, TicketNames.channel("가".repeat(80), user));

        String thread = TicketNames.thread("가".repeat(80), user, DATE, USER_ID);
        assertEquals(100, thread.length());
        assertTrue(thread.endsWith("-" + user + "-2026-01-02-" + USER_ID));
    }

    @Test
    void userNameIsCutTooWhenItIsTooLong() {
        String thread = TicketNames.thread("문의", "u".repeat(200), DATE, USER_ID);
        assertEquals(100, thread.length());
        assertTrue(thread.startsWith("문의-u"));
        assertTrue(thread.endsWith("u-2026-01-02-" + USER_ID));
    }

    @Test
    void emojiIsNotCutInHalf() {
        for (String user : new String[]{"ab", "abc"}) {
            String name = TicketNames.channel("😀".repeat(80), user);
            assertTrue(name.length() <= 100);
            assertTrue(name.endsWith("-" + user));
            assertFalse(Character.isHighSurrogate(name.charAt(name.lastIndexOf('-') - 1)));
        }
    }
}
