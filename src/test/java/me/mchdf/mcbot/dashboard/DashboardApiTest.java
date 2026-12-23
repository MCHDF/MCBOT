package me.mchdf.mcbot.dashboard;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

class DashboardApiTest {

    private static final String TOKEN = "t".repeat(DashboardApi.MIN_TOKEN_LENGTH);
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0, (byte) 0xFF};

    /** 받은 호출을 기록하는 가짜 백엔드 */
    private static final class FakeBackend implements DashboardBackend {
        final List<String> calls = new ArrayList<>();

        private JsonObject record(String call) {
            calls.add(call);
            JsonObject json = new JsonObject();
            json.addProperty("ok", true);
            return json;
        }

        @Override
        public JsonObject meta() {
            return record("meta");
        }

        @Override
        public JsonArray managedGuilds(long userId, Set<Long> administratorOf) {
            calls.add("guilds:" + userId + ":" + new TreeSet<>(administratorOf));
            return new JsonArray();
        }

        @Override
        public JsonObject guild(long guildId, long userId) throws ApiException {
            if (guildId == 404) {
                throw new ApiException(404, "guild_not_found", "봇이 이 서버에 없어요.");
            }
            if (guildId == 500) {
                throw new IllegalStateException("boom");
            }
            return record("guild:" + guildId + ":" + userId);
        }

        @Override
        public JsonObject updateLog(long guildId, long userId, JsonObject body) throws ApiException {
            if (body.has("invalid")) {
                throw ApiException.invalid(List.of("문제 1", "문제 2"));
            }
            return record("log:" + guildId + ":" + userId + ":" + body);
        }

        @Override
        public JsonObject updateCountChannel(long guildId, long userId, JsonObject body) {
            return record("count:" + guildId + ":" + userId);
        }

        @Override
        public JsonObject updateInfoOthers(long guildId, long userId, JsonObject body) {
            return record("info:" + guildId + ":" + userId);
        }

        @Override
        public JsonObject ticket(long guildId, long userId) {
            JsonObject json = record("ticket:" + guildId + ":" + userId);
            json.addProperty("notice", (String) null);
            return json;
        }

        @Override
        public JsonObject updateTicket(long guildId, long userId, JsonObject body) {
            return record("ticket-save:" + guildId + ":" + userId + ":" + body);
        }

        @Override
        public JsonObject postTicketPanel(long guildId, long userId, JsonObject body) {
            return record("ticket-panel:" + guildId + ":" + userId + ":" + body);
        }

        @Override
        public JsonObject createRole(long guildId, long userId, JsonObject body) {
            return record("role:" + guildId + ":" + userId + ":" + body);
        }

        @Override
        public JsonObject access(long guildId, long userId) {
            return record("access:" + guildId + ":" + userId);
        }

        @Override
        public JsonObject updateAccess(long guildId, long userId, JsonObject body) {
            return record("access-save:" + guildId + ":" + userId + ":" + body);
        }

        @Override
        public JsonArray searchMembers(long guildId, long userId, String query) {
            calls.add("members:" + guildId + ":" + userId + ":" + query);
            return new JsonArray();
        }

        @Override
        public JsonObject card(long userId) {
            return record("card:" + userId);
        }

        @Override
        public JsonObject updateCard(long userId, JsonObject body) {
            return record("card-save:" + userId + ":" + body);
        }

        @Override
        public byte[] cardPreview(long userId, String theme, String accent, String banner) throws ApiException {
            if ("nope".equals(theme)) {
                throw ApiException.invalid(List.of("없는 카드 테마예요."));
            }
            calls.add("card-preview:" + userId + ":" + theme + ":" + accent + ":" + banner);
            return PNG;
        }
    }

    private final FakeBackend backend = new FakeBackend();
    private final HttpClient client = HttpClient.newHttpClient();
    private DashboardApi api;

    @BeforeEach
    void start() throws Exception {
        api = DashboardApi.start("127.0.0.1", 0, TOKEN, backend);
    }

    @AfterEach
    void stop() {
        api.stop();
    }

    private HttpResponse<String> send(String method, String path, String token, String userId, String body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + api.port() + path))
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (userId != null) request.header("X-User-Id", userId);
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String error(HttpResponse<String> response) {
        return JsonParser.parseString(response.body()).getAsJsonObject().get("error").getAsString();
    }

    @Test
    void refusesShortTokens() {
        assertThrows(IllegalArgumentException.class, () -> DashboardApi.start("127.0.0.1", 0, "short", backend));
    }

    @Test
    void requiresTheToken() throws Exception {
        assertEquals(401, send("GET", "/api/guilds/1", null, "2", null).statusCode());
        assertEquals(401, send("GET", "/api/guilds/1", TOKEN + "x", "2", null).statusCode());
        assertEquals(401, send("GET", "/nothing", null, null, null).statusCode());
        assertTrue(backend.calls.isEmpty());
    }

    @Test
    void readsTheGuildsToCheckForAdministrators() throws Exception {
        for (String query : List.of("", "?administrator=", "?administrator=3", "?administrator=3,1")) {
            assertEquals(200, send("GET", "/api/users/7/guilds" + query, TOKEN, null, null).statusCode(), query);
        }
        assertEquals(400, send("GET", "/api/users/7/guilds?administrator=3,x", TOKEN, null, null).statusCode());
        assertEquals(List.of("guilds:7:[]", "guilds:7:[]", "guilds:7:[3]", "guilds:7:[1, 3]"), backend.calls);
    }

    @Test
    void routesRequests() throws Exception {
        assertEquals(200, send("GET", "/api/meta", TOKEN, null, null).statusCode());
        assertEquals(200, send("GET", "/api/users/7/guilds", TOKEN, null, null).statusCode());
        assertEquals(200, send("GET", "/api/guilds/1", TOKEN, "2", null).statusCode());
        assertEquals(200, send("PUT", "/api/guilds/1/log", TOKEN, "2", "{\"a\":1}").statusCode());
        assertEquals(200, send("PUT", "/api/guilds/1/count-channel", TOKEN, "2", "{}").statusCode());
        assertEquals(200, send("PUT", "/api/guilds/1/info-others", TOKEN, "2", "{}").statusCode());
        assertEquals(List.of("meta", "guilds:7:[]", "guild:1:2", "log:1:2:{\"a\":1}", "count:1:2", "info:1:2"), backend.calls);
    }

    @Test
    void routesAccessRequests() throws Exception {
        assertEquals(200, send("GET", "/api/guilds/1/access", TOKEN, "2", null).statusCode());
        assertEquals(200, send("PUT", "/api/guilds/1/access", TOKEN, "2", "{\"roleIds\":[]}").statusCode());
        assertEquals(200, send("GET", "/api/guilds/1/members?q=%EB%B3%84", TOKEN, "2", null).statusCode());
        assertEquals(405, send("POST", "/api/guilds/1/access", TOKEN, "2", "{}").statusCode());
        assertEquals(405, send("PUT", "/api/guilds/1/members", TOKEN, "2", "{}").statusCode());
        assertEquals(400, send("GET", "/api/guilds/1/access", TOKEN, null, null).statusCode());
        assertEquals(400, send("GET", "/api/guilds/1/members?q=a", TOKEN, null, null).statusCode());
        assertEquals(List.of("access:1:2", "access-save:1:2:{\"roleIds\":[]}", "members:1:2:별"), backend.calls);
    }

    @Test
    void routesTicketRequests() throws Exception {
        assertEquals(200, send("GET", "/api/guilds/1/ticket", TOKEN, "2", null).statusCode());
        assertEquals(200, send("PUT", "/api/guilds/1/ticket", TOKEN, "2", "{\"a\":1}").statusCode());
        assertEquals(200, send("POST", "/api/guilds/1/ticket/panel", TOKEN, "2", "{\"channelId\":\"3\"}").statusCode());
        assertEquals(200, send("POST", "/api/guilds/1/roles", TOKEN, "2", "{\"name\":\"문의\"}").statusCode());
        assertEquals(405, send("POST", "/api/guilds/1/ticket", TOKEN, "2", "{}").statusCode());
        assertEquals(405, send("PUT", "/api/guilds/1/ticket/panel", TOKEN, "2", "{}").statusCode());
        assertEquals(405, send("GET", "/api/guilds/1/roles", TOKEN, "2", null).statusCode());
        for (String path : List.of("/api/guilds/1/ticket/panel", "/api/guilds/1/roles")) {
            assertEquals(400, send("POST", path, TOKEN, null, "{}").statusCode());
            assertEquals(400, send("POST", path, TOKEN, "2", "not json").statusCode());
        }
        assertEquals(400, send("GET", "/api/guilds/1/ticket", TOKEN, null, null).statusCode());
        assertEquals(List.of("ticket:1:2", "ticket-save:1:2:{\"a\":1}", "ticket-panel:1:2:{\"channelId\":\"3\"}",
                "role:1:2:{\"name\":\"문의\"}"), backend.calls);
    }

    @Test
    void keepsNullValuesInResponses() throws Exception {
        // 웹은 null과 없는 값을 구분하므로 빠지면 안 된다.
        assertEquals("{\"ok\":true,\"notice\":null}", send("GET", "/api/guilds/1/ticket", TOKEN, "2", null).body());
    }

    @Test
    void routesCardRequests() throws Exception {
        assertEquals(200, send("GET", "/api/users/7/card", TOKEN, null, null).statusCode());
        assertEquals(200, send("PUT", "/api/users/7/card", TOKEN, null, "{\"theme\":\"bold\"}").statusCode());
        assertEquals(405, send("POST", "/api/users/7/card", TOKEN, null, "{}").statusCode());
        assertEquals(400, send("PUT", "/api/users/7/card", TOKEN, null, "not json").statusCode());
        assertEquals(404, send("GET", "/api/users/me/card", TOKEN, null, null).statusCode());
        assertEquals(List.of("card:7", "card-save:7:{\"theme\":\"bold\"}"), backend.calls);
    }

    @Test
    void sendsCardPreviewsAsPng() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(
                        "http://127.0.0.1:" + api.port() + "/api/users/7/card/preview?theme=bold&accent=2&banner=false&theme=dark"))
                .header("Authorization", "Bearer " + TOKEN).build();
        HttpResponse<byte[]> image = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(200, image.statusCode());
        assertEquals("image/png", image.headers().firstValue("Content-Type").orElse(""));
        assertArrayEquals(PNG, image.body());

        // 값이 없으면 null로 넘겨 저장된 값을 쓰게 한다.
        assertEquals(200, send("GET", "/api/users/7/card/preview", TOKEN, null, null).statusCode());
        assertEquals(List.of("card-preview:7:bold:2:false", "card-preview:7:null:null:null"), backend.calls);

        // 오류는 다른 주소처럼 JSON으로 알린다.
        HttpResponse<String> invalid = send("GET", "/api/users/7/card/preview?theme=nope", TOKEN, null, null);
        assertEquals(422, invalid.statusCode());
        assertEquals("invalid_settings", error(invalid));
        assertEquals(405, send("PUT", "/api/users/7/card/preview", TOKEN, null, "{}").statusCode());
    }

    @Test
    void guildRequestsNeedTheUser() throws Exception {
        assertEquals(400, send("GET", "/api/guilds/1", TOKEN, null, null).statusCode());
        assertEquals(400, send("GET", "/api/guilds/1", TOKEN, "me", null).statusCode());
        assertEquals(400, send("PUT", "/api/guilds/1/log", TOKEN, null, "{}").statusCode());
        assertTrue(backend.calls.isEmpty());
    }

    @Test
    void rejectsWrongMethodsPathsAndBodies() throws Exception {
        assertEquals(405, send("POST", "/api/guilds/1", TOKEN, "2", "{}").statusCode());
        assertEquals(405, send("GET", "/api/guilds/1/log", TOKEN, "2", null).statusCode());
        assertEquals(404, send("GET", "/api/guilds/abc", TOKEN, "2", null).statusCode());
        assertEquals(404, send("PUT", "/api/guilds/1/unknown", TOKEN, "2", "{}").statusCode());
        assertEquals(400, send("PUT", "/api/guilds/1/log", TOKEN, "2", "not json").statusCode());
        assertEquals(400, send("PUT", "/api/guilds/1/log", TOKEN, "2", "[1]").statusCode());
        assertEquals(413, send("PUT", "/api/guilds/1/log", TOKEN, "2", "{\"a\":\"" + "x".repeat(70_000) + "\"}").statusCode());
        assertTrue(backend.calls.isEmpty());
    }

    @Test
    void passesBackendErrorsThrough() throws Exception {
        HttpResponse<String> missing = send("GET", "/api/guilds/404", TOKEN, "2", null);
        assertEquals(404, missing.statusCode());
        assertEquals("guild_not_found", error(missing));

        HttpResponse<String> invalid = send("PUT", "/api/guilds/1/log", TOKEN, "2", "{\"invalid\":true}");
        assertEquals(422, invalid.statusCode());
        assertEquals(2, JsonParser.parseString(invalid.body()).getAsJsonObject().getAsJsonArray("problems").size());

        HttpResponse<String> broken = send("GET", "/api/guilds/500", TOKEN, "2", null);
        assertEquals(500, broken.statusCode());
        assertEquals("internal", error(broken));
    }
}
