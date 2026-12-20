package me.mchdf.mcbot.dashboard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.log.LogCategory;
import me.mchdf.mcbot.log.LogConfig;
import me.mchdf.mcbot.log.LogConfig.CategorySettings;
import me.mchdf.mcbot.log.LogEvent;

class LogConfigJsonTest {

    // JavaScript 숫자(2^53)를 넘는 ID
    private static final long BIG_ID = 1234567890123456789L;

    private static JsonObject json(String text) {
        return JsonParser.parseString(text.replace('\'', '"')).getAsJsonObject();
    }

    @Test
    void roundTripKeepsEverything() throws ApiException {
        LogConfig config = LogConfig.defaults()
                .withDefaultChannel(BIG_ID)
                .with(LogCategory.MESSAGE, new CategorySettings(true, 42L,
                        Set.of(LogEvent.MESSAGE_DELETE, LogEvent.MESSAGE_UPDATE), new java.util.LinkedHashSet<>(List.of(7L, 8L)), true))
                .with(LogCategory.VOICE, new CategorySettings(true, null,
                        Set.of(LogEvent.VOICE_MOVE), Set.of(), false));

        JsonObject json = LogConfigJson.toJson(config);
        assertEquals("1234567890123456789", json.get("defaultChannelId").getAsString());
        assertEquals(config, LogConfigJson.fromJson(json, LogConfig.defaults()));
    }

    @Test
    void idsAreStringsAndNullStaysNull() {
        JsonObject json = LogConfigJson.toJson(LogConfig.defaults());
        assertTrue(json.get("defaultChannelId").isJsonNull());
        JsonObject message = json.getAsJsonObject("categories").getAsJsonObject("message");
        assertTrue(message.get("channelId").isJsonNull());
        assertFalse(message.get("enabled").getAsBoolean());
        assertEquals(3, message.getAsJsonArray("events").size());
    }

    @Test
    void missingCategoryKeepsCurrentSettings() throws ApiException {
        LogConfig current = LogConfig.defaults()
                .with(LogCategory.MEMBER, CategorySettings.defaults(LogCategory.MEMBER).withEnabled(true).withChannel(5L));
        LogConfig parsed = LogConfigJson.fromJson(json("{'defaultChannelId':'9','categories':{}}"), current);
        assertEquals(9L, parsed.defaultChannelId());
        assertEquals(current.get(LogCategory.MEMBER), parsed.get(LogCategory.MEMBER));
    }

    @Test
    void messageCategoryAlwaysIgnoresBots() throws ApiException {
        LogConfig parsed = LogConfigJson.fromJson(json("{'defaultChannelId':null,'categories':{'message':"
                + "{'enabled':true,'channelId':'1','events':['message_delete'],'excludedChannels':[],'ignoreBots':false}}}"),
                LogConfig.defaults());
        assertTrue(parsed.get(LogCategory.MESSAGE).ignoreBots());
        assertNull(parsed.defaultChannelId());
    }

    @Test
    void rejectsMalformedInput() {
        String category = "{'enabled':true,'channelId':null,'events':%s,'excludedChannels':%s,'ignoreBots':true}";
        List<String> bad = List.of(
                "{'categories':{}}",                                              // defaultChannelId 없음
                "{'defaultChannelId':null}",                                      // categories 없음
                "{'defaultChannelId':123,'categories':{}}",                       // 숫자 ID
                "{'defaultChannelId':'abc','categories':{}}",
                "{'defaultChannelId':'99999999999999999999','categories':{}}",    // 64비트 초과
                "{'defaultChannelId':null,'categories':{'unknown':{}}}",
                "{'defaultChannelId':null,'categories':{'message':" + category.formatted("['voice_join']", "[]") + "}}",
                "{'defaultChannelId':null,'categories':{'member':" + category.formatted("['member_join']", "['1']") + "}}",
                "{'defaultChannelId':null,'categories':{'message':{'enabled':'yes','channelId':null,'events':[],"
                        + "'excludedChannels':[],'ignoreBots':true}}}");
        for (String text : bad) {
            ApiException e = assertThrows(ApiException.class,
                    () -> LogConfigJson.fromJson(json(text), LogConfig.defaults()), text);
            assertEquals(400, e.status, text);
        }
    }

    @Test
    void limitsExcludedChannels() {
        StringBuilder ids = new StringBuilder();
        for (int i = 1; i <= LogConfigJson.MAX_EXCLUDED_CHANNELS + 1; i++) {
            ids.append(i == 1 ? "" : ",").append("'").append(i).append("'");
        }
        String text = "{'defaultChannelId':null,'categories':{'message':{'enabled':false,'channelId':null,"
                + "'events':[],'excludedChannels':[" + ids + "],'ignoreBots':true}}}";
        assertThrows(ApiException.class, () -> LogConfigJson.fromJson(json(text), LogConfig.defaults()));
    }

    @Test
    void categoryDefinitionsFollowTheEnums() {
        var categories = DashboardService.logCategories();
        assertEquals(LogCategory.values().length, categories.size());
        JsonObject message = categories.get(0).getAsJsonObject();
        assertEquals("message", message.get("key").getAsString());
        assertEquals("#F0B232", message.get("color").getAsString());
        assertFalse(message.get("botsToggleable").getAsBoolean());
        assertEquals(LogCategory.MESSAGE.events().size(), message.getAsJsonArray("events").size());
    }

    @Test
    void countTitleFallsBackToDefaultAndIsLimited() throws ApiException {
        assertEquals(GuildData.DEFAULT_COUNT_CHANNEL_TITLE, DashboardService.readTitle(null));
        assertEquals(GuildData.DEFAULT_COUNT_CHANNEL_TITLE, DashboardService.readTitle(JsonParser.parseString("\"   \"")));
        assertEquals("유저 수 :", DashboardService.readTitle(JsonParser.parseString("\" 유저 수 : \"")));
        String tooLong = "\"" + "가".repeat(DashboardService.MAX_COUNT_TITLE_LENGTH + 1) + "\"";
        assertEquals(422, assertThrows(ApiException.class,
                () -> DashboardService.readTitle(JsonParser.parseString(tooLong))).status);
        assertEquals(400, assertThrows(ApiException.class,
                () -> DashboardService.readTitle(JsonParser.parseString("5"))).status);
    }
}
