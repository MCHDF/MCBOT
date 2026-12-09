package me.mchdf.mcbot.log;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class LogCardsTest {

    @Test
    void formatSizeUsesReadableUnits() {
        assertEquals("512 B", LogCards.formatSize(512));
        assertEquals("12 KB", LogCards.formatSize(12 * 1024));
        assertEquals("2.4 MB", LogCards.formatSize((long) (2.4 * 1024 * 1024)));
        assertEquals("148 MB", LogCards.formatSize(148L * 1024 * 1024));
    }

    @Test
    void uploadNameReplacesSpacesAndSymbols() {
        Set<String> used = new HashSet<>();
        assertEquals("공지_초안.pdf", LogCards.uploadName("공지 초안.pdf", used));
        assertEquals("맵_설정_v2_.zip", LogCards.uploadName("맵 설정(v2).zip", used));
    }

    @Test
    void uploadNameMakesDuplicatesUnique() {
        Set<String> used = new HashSet<>();
        assertEquals("image.png", LogCards.uploadName("image.png", used));
        assertEquals("2_image.png", LogCards.uploadName("image.png", used));
        assertEquals("3_image.png", LogCards.uploadName("IMAGE.png", used).toLowerCase());
    }

    @Test
    void uploadNameNeverEmpty() {
        assertEquals("file", LogCards.uploadName("", new HashSet<>()));
        assertEquals("file___", LogCards.uploadName("???", new HashSet<>()));
    }
}
