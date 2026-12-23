package me.mchdf.mcbot.task;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SaveGuildDataTest {

    @Test
    void oneFailingGuildDoesNotStopTheRest() {
        List<String> saved = new ArrayList<>();
        SaveGuildData.forEachGuild(List.of("1", "2", "3"), id -> {
            if (id.equals("2")) {
                throw new IllegalStateException("봇이 나간 길드");
            }
            saved.add(id);
        });
        assertEquals(List.of("1", "3"), saved);
    }
}
