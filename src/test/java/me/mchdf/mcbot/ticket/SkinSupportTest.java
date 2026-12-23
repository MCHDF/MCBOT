package me.mchdf.mcbot.ticket;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkinSupportTest {

    @Test
    void fallsBackToDefaultGuildWhenNotConfigured() {
        assertTrue(SkinSupport.isAvailableIn("1", null, "1"));
        assertFalse(SkinSupport.isAvailableIn("2", null, "1"));
        assertFalse(SkinSupport.isAvailableIn("1", null, null));
    }

    @Test
    void configuredGuildsReplaceTheDefault() {
        assertTrue(SkinSupport.isAvailableIn("2", "2, 3", "1"));
        assertTrue(SkinSupport.isAvailableIn("3", "2, 3", "1"));
        assertFalse(SkinSupport.isAvailableIn("1", "2, 3", "1"));
    }

    @Test
    void emptyValueTurnsItOffEverywhere() {
        assertFalse(SkinSupport.isAvailableIn("1", "", "1"));
    }
}
