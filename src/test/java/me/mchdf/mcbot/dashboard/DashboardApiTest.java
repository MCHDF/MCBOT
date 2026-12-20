package me.mchdf.mcbot.dashboard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

class DashboardApiTest {

    private static final String TOKEN = "t".repeat(DashboardApi.MIN_TOKEN_LENGTH);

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
        public JsonArray ownedGuilds(long userId) {
            calls.add("guilds:" + userId);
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
    void routesRequests() throws Exception {
        assertEquals(200, send("GET", "/api/meta", TOKEN, null, null).statusCode());
        assertEquals(200, send("GET", "/api/users/7/guilds", TOKEN, null, null).statusCode());
        assertEquals(200, send("GET", "/api/guilds/1", TOKEN, "2", null).statusCode());
        assertEquals(200, send("PUT", "/api/guilds/1/log", TOKEN, "2", "{\"a\":1}").statusCode());
        assertEquals(200, send("PUT", "/api/guilds/1/count-channel", TOKEN, "2", "{}").statusCode());
        assertEquals(200, send("PUT", "/api/guilds/1/info-others", TOKEN, "2", "{}").statusCode());
        assertEquals(List.of("meta", "guilds:7", "guild:1:2", "log:1:2:{\"a\":1}", "count:1:2", "info:1:2"), backend.calls);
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
