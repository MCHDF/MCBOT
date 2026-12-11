package me.mchdf.mcbot.log;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import me.mchdf.mcbot.database.query.Messages.Revision;
import me.mchdf.mcbot.database.query.Messages.StoredMessage;
import net.dv8tion.jda.api.components.container.Container;
import net.dv8tion.jda.api.components.filedisplay.FileDisplay;
import net.dv8tion.jda.api.components.textdisplay.TextDisplay;
import net.dv8tion.jda.api.utils.FileUpload;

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
    void editTranscriptOnlyForLongContent() {
        assertNull(LogCards.editTranscript(1182L, "짧은 글", "짧은 글 수정"));
        assertNull(LogCards.editTranscript(1182L, null, "a".repeat(500)));

        FileUpload byLength = LogCards.editTranscript(123451182L, "a".repeat(501), "b");
        assertNotNull(byLength);
        assertEquals("수정내역_1182.txt", byLength.getName());

        assertNotNull(LogCards.editTranscript(1L, "1\n2\n3\n4\n5\n6\n7\n8\n9", "짧음"));
    }

    @Test
    void editHistoryListsEveryVersion() {
        Instant t = Instant.parse("2026-12-09T03:00:00Z");
        StoredMessage message = new StoredMessage(1182L, 1L, 2L, 3L, "세 번째", t, t.plusSeconds(120), null);
        List<Revision> revisions = List.of(
                new Revision(1, "첫 번째", t.plusSeconds(60)),
                new Revision(2, "두 번째", t.plusSeconds(120)));

        String text = texts(LogCards.editHistory(message, revisions));
        assertTrue(text.contains("수정 기록 · 2번 수정"));
        assertTrue(text.contains("**원본**"));
        assertTrue(text.contains("> 첫 번째"));
        assertTrue(text.contains("**1번째 수정**"));
        assertTrue(text.contains("**현재 (2번째 수정)**"));
        assertTrue(text.contains("> 세 번째"));
    }

    @Test
    void editHistoryMovesOldVersionsToFile() {
        Instant t = Instant.parse("2026-12-09T03:00:00Z");
        StoredMessage message = new StoredMessage(1L, 1L, 2L, 3L, "최신", t, t, t);
        List<Revision> revisions = new ArrayList<>();
        for (int i = 1; i <= 12; i++) revisions.add(new Revision(i, "판 " + i, t.plusSeconds(i)));

        Container card = LogCards.editHistory(message, revisions);
        String text = texts(card);
        assertTrue(text.contains("이전 5판은 아래 파일에 있어요"));
        assertTrue(text.contains("삭제 전 마지막 내용"));
        assertTrue(card.getComponents().stream().anyMatch(c -> c instanceof FileDisplay));
    }

    private static String texts(Container card) {
        return card.getComponents().stream()
                .filter(c -> c instanceof TextDisplay)
                .map(c -> ((TextDisplay) c).getContent())
                .reduce("", (a, b) -> a + "\n" + b);
    }

    @Test
    void uploadNameNeverEmpty() {
        assertEquals("file", LogCards.uploadName("", new HashSet<>()));
        assertEquals("file___", LogCards.uploadName("???", new HashSet<>()));
    }
}
