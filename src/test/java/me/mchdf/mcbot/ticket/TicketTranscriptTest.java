package me.mchdf.mcbot.ticket;

import java.util.List;

import net.dv8tion.jda.api.entities.Message;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TicketTranscriptTest {

    @Test
    void shortMessageStaysInOnePart() {
        assertEquals(List.of("**별빛**: 안녕하세요"), TicketTranscript.render("별빛", "안녕하세요"));
        assertEquals(List.of("**별빛**: "), TicketTranscript.render("별빛", ""));
    }

    @Test
    void messageAtDiscordLimitIsSplitWithoutLoss() {
        String content = "가".repeat(Message.MAX_CONTENT_LENGTH);
        List<String> parts = TicketTranscript.render("별빛", content);
        assertEquals(2, parts.size());
        assertAllSendable(parts);
        assertEquals("**별빛**: " + content, String.join("", parts));
    }

    @Test
    void splitPrefersLineBreaks() {
        String first = "가".repeat(1500);
        List<String> parts = TicketTranscript.render("별빛", first + "\n" + "나".repeat(1500));
        assertEquals(2, parts.size());
        assertAllSendable(parts);
        assertEquals("**별빛**: " + first, parts.get(0).strip());
    }

    @Test
    void emojiIsNotCutInHalf() {
        for (String name : List.of("a", "ab")) {
            String content = "😀".repeat(2000);
            List<String> parts = TicketTranscript.render(name, content);
            assertAllSendable(parts);
            parts.forEach(part -> assertFalse(Character.isHighSurrogate(part.charAt(part.length() - 1))));
            assertEquals("**" + name + "**: " + content, String.join("", parts));
        }
    }

    @Test
    void blankPartsAreDropped() {
        List<String> parts = TicketTranscript.render("별빛", "\n".repeat(5000) + "끝");
        assertAllSendable(parts);
        assertTrue(parts.getLast().endsWith("끝"));
    }

    private static void assertAllSendable(List<String> parts) {
        parts.forEach(part -> {
            assertTrue(part.length() <= Message.MAX_CONTENT_LENGTH);
            assertFalse(part.isBlank());
        });
    }
}
