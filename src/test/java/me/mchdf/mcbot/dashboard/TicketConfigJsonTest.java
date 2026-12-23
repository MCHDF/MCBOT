package me.mchdf.mcbot.dashboard;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import me.mchdf.mcbot.ticket.TicketButton;
import me.mchdf.mcbot.ticket.TicketConfig;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TicketConfigJsonTest {

    private static final TicketConfig SAVED = new TicketConfig(true, "제목", "내용", List.of(
            new TicketButton(5, true, "문의", "📩", "열림", "안내", Set.of(30L, 10L, 99L), "SUPPORT"),
            new TicketButton(6, false, "신고", null, "열림", "안내", Set.of(), null)),
            100L, 200L, Set.of(20L, 10L), Set.of(30L), new TicketConfig.Panel(300, 400));

    @Test
    void writesRolesInScreenOrderWithoutDeletedOnes() {
        JsonObject json = TicketConfigJson.toJson(SAVED, List.of(30L, 20L, 10L));
        assertEquals("[\"20\",\"10\"]", json.get("creatorRoleIds").toString());
        JsonObject button = json.getAsJsonArray("buttons").get(0).getAsJsonObject();
        assertEquals("[\"30\",\"10\"]", button.get("mentionRoleIds").toString());
        assertEquals("5", button.get("id").getAsString());
        assertEquals("100", json.get("categoryId").getAsString());
        assertEquals(JsonNull.INSTANCE, json.getAsJsonArray("buttons").get(1).getAsJsonObject().get("emoji"));
    }

    @Test
    void unsavedButtonsHaveNoId() {
        JsonObject json = TicketConfigJson.toJson(TicketConfig.defaults(), List.of());
        assertEquals(JsonNull.INSTANCE, json.getAsJsonArray("buttons").get(0).getAsJsonObject().get("id"));
        assertEquals(JsonNull.INSTANCE, json.get("categoryId"));
    }

    @Test
    void readsBackWhatItWrote() throws Exception {
        TicketConfig read = TicketConfigJson.fromJson(TicketConfigJson.toJson(SAVED, List.of(10L, 20L, 30L, 99L)), SAVED);
        assertEquals(SAVED, read);
    }

    @Test
    void keepsLegacyTypeAndIgnoresTheOneInTheRequest() throws Exception {
        JsonObject json = TicketConfigJson.toJson(SAVED, List.of());
        json.getAsJsonArray("buttons").get(1).getAsJsonObject().addProperty("legacyType", "HANSEI");
        TicketConfig read = TicketConfigJson.fromJson(json, SAVED);
        assertEquals("SUPPORT", read.buttons().get(0).legacyType());
        assertNull(read.buttons().get(1).legacyType());
    }

    @Test
    void buttonsKeepTheirStateWhenTheRequestDoesNotSayIt() throws Exception {
        JsonObject json = TicketConfigJson.toJson(SAVED, List.of());
        json.getAsJsonArray("buttons").forEach(button -> button.getAsJsonObject().remove("enabled"));
        json.getAsJsonArray("buttons").add(json.getAsJsonArray("buttons").get(1).deepCopy());
        json.getAsJsonArray("buttons").get(2).getAsJsonObject().add("id", JsonNull.INSTANCE);
        assertEquals(List.of(true, false, true), TicketConfigJson.fromJson(json, SAVED).buttons().stream().map(TicketButton::enabled).toList());

        json.getAsJsonArray("buttons").get(0).getAsJsonObject().addProperty("enabled", "no");
        assertEquals(400, assertThrows(ApiException.class, () -> TicketConfigJson.fromJson(json, SAVED)).status);
    }

    @Test
    void unknownButtonIdsBecomeNewButtons() throws Exception {
        JsonObject json = TicketConfigJson.toJson(SAVED, List.of());
        json.getAsJsonArray("buttons").get(0).getAsJsonObject().addProperty("id", "777");
        json.getAsJsonArray("buttons").get(1).getAsJsonObject().addProperty("id", "0");
        TicketConfig read = TicketConfigJson.fromJson(json, SAVED);
        assertEquals(TicketButton.NEW, read.buttons().get(0).id());
        assertNull(read.buttons().get(0).legacyType());
        assertEquals(TicketButton.NEW, read.buttons().get(1).id());
    }

    @Test
    void stripsTextAndTreatsBlankEmojiAsNone() throws Exception {
        JsonObject json = TicketConfigJson.toJson(SAVED, List.of());
        json.addProperty("panelTitle", "  제목 \n");
        json.getAsJsonArray("buttons").get(0).getAsJsonObject().addProperty("emoji", " ");
        TicketConfig read = TicketConfigJson.fromJson(json, SAVED);
        assertEquals("제목", read.panelTitle());
        assertNull(read.buttons().get(0).emoji());
    }

    @Test
    void rejectsMalformedBodies() {
        String valid = TicketConfigJson.toJson(SAVED, List.of()).toString();
        for (String[] change : new String[][]{
                {"enabled", "\"yes\""}, {"enabled", null}, {"panelTitle", "null"}, {"panelDescription", "3"},
                {"buttons", "null"}, {"buttons", "[1]"}, {"buttons", "[{}]"}, {"categoryId", "123"}, {"logChannelId", "\"abc\""},
                {"creatorRoleIds", "null"}, {"staffRoleIds", "[null]"}, {"staffRoleIds", "[1]"}}) {
            JsonObject json = JsonParser.parseString(valid).getAsJsonObject();
            json.remove(change[0]);
            if (change[1] != null) {
                json.add(change[0], JsonParser.parseString(change[1]));
            }
            ApiException error = assertThrows(ApiException.class, () -> TicketConfigJson.fromJson(json, SAVED), String.join("=", change[0], change[1]));
            assertEquals(400, error.status);
        }
    }
}
