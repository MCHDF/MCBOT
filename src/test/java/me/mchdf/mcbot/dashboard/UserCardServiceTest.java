package me.mchdf.mcbot.dashboard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import me.mchdf.mcbot.dashboard.UserCardService.Choice;
import me.mchdf.mcbot.xp.XPCardLoader.Snapshot;
import me.mchdf.mcbot.xp.card.CardTheme;

class UserCardServiceTest {

    /** 저장된 값: 링 프로그레스 · 2번 색 · 배경 단색 */
    private static final Snapshot SAVED = new Snapshot("7", "tester", 3, 120, 5, CardTheme.RING, 2, false);

    private static Choice fromJson(String json) throws ApiException {
        JsonObject body = JsonParser.parseString(json).getAsJsonObject();
        return UserCardService.choice(body.get("theme"), body.get("accent"), body.get("banner"), SAVED);
    }

    private static int status(String json) {
        return assertThrows(ApiException.class, () -> fromJson(json)).status;
    }

    @Test
    void previewFallsBackToSavedValues() throws ApiException {
        assertEquals(new Choice(CardTheme.RING, 2, false), UserCardService.choice((String) null, null, null, SAVED));
        assertEquals(new Choice(CardTheme.RING, 1, true), UserCardService.choice(null, "1", "true", SAVED));
        assertEquals(new Choice(CardTheme.BOLD, 3, true), UserCardService.choice("bold", "3", "1", SAVED));
    }

    @Test
    void switchingThemesStartsFromItsFirstColor() throws ApiException {
        assertEquals(new Choice(CardTheme.BOLD, 0, false), UserCardService.choice("bold", null, null, SAVED));
        assertEquals(new Choice(CardTheme.RING, 2, false), UserCardService.choice("ring", null, null, SAVED));
    }

    @Test
    void previewRejectsUnknownValues() {
        assertEquals(422, assertThrows(ApiException.class, () -> UserCardService.choice("nope", null, null, SAVED)).status);
        assertEquals(422, assertThrows(ApiException.class, () -> UserCardService.choice("bold", "4", null, SAVED)).status);
        assertEquals(422, assertThrows(ApiException.class, () -> UserCardService.choice("bold", "-1", null, SAVED)).status);
        assertEquals(400, assertThrows(ApiException.class, () -> UserCardService.choice("bold", "x", null, SAVED)).status);
        assertEquals(400, assertThrows(ApiException.class, () -> UserCardService.choice("bold", "0", "yes", SAVED)).status);
    }

    @Test
    void readsSaveRequests() throws ApiException {
        assertEquals(new Choice(CardTheme.BOLD, 1, true), fromJson("{\"theme\":\"bold\",\"accent\":1,\"banner\":true}"));
        // banner가 없으면 저장된 값
        assertEquals(new Choice(CardTheme.DARK, 0, false), fromJson("{\"theme\":\"dark\",\"accent\":0}"));
        assertEquals(new Choice(CardTheme.DARK, 0, false), fromJson("{\"theme\":\"dark\",\"accent\":0,\"banner\":null}"));
    }

    @Test
    void rejectsBadSaveRequests() {
        assertEquals(400, status("{\"accent\":1}"));
        assertEquals(400, status("{\"theme\":3,\"accent\":1}"));
        assertEquals(400, status("{\"theme\":\"bold\"}"));
        assertEquals(400, status("{\"theme\":\"bold\",\"accent\":\"1\"}"));
        assertEquals(400, status("{\"theme\":\"bold\",\"accent\":1.5}"));
        assertEquals(400, status("{\"theme\":\"bold\",\"accent\":1,\"banner\":\"true\"}"));
        assertEquals(422, status("{\"theme\":\"nope\",\"accent\":1}"));
        assertEquals(422, status("{\"theme\":\"bold\",\"accent\":9}"));
        assertEquals(400, status("{\"theme\":\"bold\",\"accent\":99999999999}"));
    }

    @Test
    void listsEveryThemeWithItsColors() {
        JsonArray themes = UserCardService.themes();
        assertEquals(CardTheme.values().length, themes.size());
        for (int i = 0; i < themes.size(); i++) {
            JsonObject item = themes.get(i).getAsJsonObject();
            CardTheme theme = CardTheme.values()[i];
            assertEquals(theme.key, item.get("key").getAsString());
            assertEquals(theme.accentCount(), item.getAsJsonArray("accents").size());
            assertTrue(item.getAsJsonArray("accents").get(0).getAsString().matches("#[0-9A-F]{6}"));
            assertEquals(theme.usesBanner, item.get("usesBanner").getAsBoolean());
        }
        assertFalse(themes.get(0).getAsJsonObject().get("label").getAsString().isBlank());
    }
}
