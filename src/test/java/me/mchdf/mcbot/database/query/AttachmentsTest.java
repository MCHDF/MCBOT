package me.mchdf.mcbot.database.query;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AttachmentsTest {

    @Test
    void sanitizeKeepsOrdinaryNames() {
        assertEquals("사진 1.png", Attachments.sanitize("사진 1.png"));
        assertEquals("2024_photo.png", Attachments.sanitize("2024_photo.png"));
    }

    @Test
    void sanitizeRemovesPathSeparatorsAndTraversal() {
        String name = Attachments.sanitize("../../etc/passwd");
        assertFalse(name.contains("/"));
        assertFalse(name.startsWith("."));
        assertFalse(Attachments.sanitize("a\\b:c*d?.txt").matches(".*[\\\\:*?].*"));
    }

    @Test
    void sanitizeHandlesEmptyAndLongNames() {
        assertEquals("file", Attachments.sanitize("   "));
        assertTrue(Attachments.sanitize("a".repeat(500)).length() <= 150);
    }
}
