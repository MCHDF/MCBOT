package me.mchdf.mcbot.game;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CooldownTest {

    @Test
    void activeOnlyForStartedUser() {
        Cooldown cooldown = new Cooldown(60_000);

        assertFalse(cooldown.isActive("a"));
        cooldown.start("a");

        assertTrue(cooldown.isActive("a"));
        assertFalse(cooldown.isActive("b"));
    }

    @Test
    void expiresAfterDuration() throws InterruptedException {
        Cooldown cooldown = new Cooldown(20);
        cooldown.start("a");

        Thread.sleep(60);

        assertFalse(cooldown.isActive("a"));
    }
}
