package me.mchdf.mcbot.dashboard;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * 관리 홈페이지(별도 저장소 MCHDF/mcbot-web)의 서버가 호출하는 내부 HTTP API.
 * <p>
 * 브라우저가 직접 부르는 API가 아닙니다. 웹 서버가 Discord 로그인으로 확인한 사용자 ID를
 * {@code X-User-Id} 헤더에 담아 보내고, 공유 토큰({@code Authorization: Bearer})으로 자신을 증명합니다.
 * 그래서 기본값으로 127.0.0.1에만 열고, 토큰이 없으면 아예 켜지 않습니다.
 *
 * <pre>
 * GET /api/meta                           봇 이름 · 초대 주소
 * GET /api/users/{userId}/guilds          소유했거나, 관리자이거나, 접근을 허락받은 길드 목록.
 *                                         ?administrator=관리자인지 확인할 길드 ID(쉼표로 구분)
 * GET /api/guilds/{guildId}               개요 · 볼 수 있는 채널 · 설정
 * PUT /api/guilds/{guildId}/log           로그 설정 저장
 * PUT /api/guilds/{guildId}/count-channel 멤버 카운트 채널 저장
 * PUT /api/guilds/{guildId}/info-others   /info 타인 조회 저장
 * GET /api/guilds/{guildId}/ticket        티켓 설정 · 올려 둔 안내문 · 고를 수 있는 역할
 * PUT /api/guilds/{guildId}/ticket        티켓 설정 저장
 * POST /api/guilds/{guildId}/ticket/panel 티켓 안내문을 채널에 올림
 * POST /api/guilds/{guildId}/roles        권한이 없는 새 역할 만들기
 * GET /api/guilds/{guildId}/access        대시보드 접근을 허락한 역할 · 유저 (소유자만)
 * PUT /api/guilds/{guildId}/access        접근 권한 저장 (소유자만)
 * GET /api/guilds/{guildId}/members       멤버 검색 ?q= (소유자만)
 * GET /api/users/{userId}/card            XP 카드 설정 · 고를 수 있는 테마
 * PUT /api/users/{userId}/card            XP 카드 설정 저장
 * GET /api/users/{userId}/card/preview    고른 모양의 XP 카드 (PNG). ?theme=&amp;accent=&amp;banner=
 * </pre>
 * 사용자 주소({@code /api/users/...})의 사용자 ID는 웹 서버가 로그인한 사용자의 것만 넣습니다.
 */
public final class DashboardApi {

    private static final Logger LOGGER = LoggerFactory.getLogger(DashboardApi.class);

    /** 토큰이 너무 짧으면 켜지 않음 (추측 방지) */
    static final int MIN_TOKEN_LENGTH = 32;
    private static final int MAX_BODY_BYTES = 64 * 1024;

    private static final Pattern USER_GUILDS = Pattern.compile("/api/users/([0-9]{1,20})/guilds");
    private static final Pattern USER_CARD = Pattern.compile("/api/users/([0-9]{1,20})/card");
    private static final Pattern USER_CARD_PREVIEW = Pattern.compile("/api/users/([0-9]{1,20})/card/preview");
    private static final Pattern GUILD = Pattern.compile("/api/guilds/([0-9]{1,20})");
    private static final Pattern GUILD_ACCESS = Pattern.compile("/api/guilds/([0-9]{1,20})/access");
    private static final Pattern GUILD_MEMBERS = Pattern.compile("/api/guilds/([0-9]{1,20})/members");
    private static final Pattern GUILD_TICKET = Pattern.compile("/api/guilds/([0-9]{1,20})/ticket");
    private static final Pattern GUILD_TICKET_PANEL = Pattern.compile("/api/guilds/([0-9]{1,20})/ticket/panel");
    private static final Pattern GUILD_ROLES = Pattern.compile("/api/guilds/([0-9]{1,20})/roles");
    private static final Pattern GUILD_SETTING = Pattern.compile("/api/guilds/([0-9]{1,20})/(log|count-channel|info-others)");

    /** 웹은 값이 없는 것을 null로 구분하므로, 기본 설정처럼 null인 항목을 빼지 않고 그대로 보냄 */
    private static final Gson GSON = new GsonBuilder().serializeNulls().create();

    /** 응답 본문. 카드 미리보기(PNG)를 빼면 모두 JSON */
    private record Reply(String contentType, byte[] bytes) {

        static Reply json(JsonElement body) {
            return new Reply("application/json; charset=utf-8", GSON.toJson(body).getBytes(StandardCharsets.UTF_8));
        }

        static Reply png(byte[] bytes) {
            return new Reply("image/png", bytes);
        }
    }

    private final DashboardBackend backend;
    private final byte[] token;
    private final HttpServer server;
    private final ExecutorService executor;

    private DashboardApi(DashboardBackend backend, String token, HttpServer server) {
        this.backend = backend;
        this.token = token.getBytes(StandardCharsets.UTF_8);
        this.server = server;
        AtomicInteger counter = new AtomicInteger();
        this.executor = Executors.newFixedThreadPool(4, runnable -> {
            Thread thread = new Thread(runnable, "dashboard-api-" + counter.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
    }

    /**
     * API 서버를 띄웁니다.
     *
     * @param port 0이면 빈 포트를 고름 (테스트용)
     */
    public static DashboardApi start(String host, int port, String token, DashboardBackend backend) throws IOException {
        if (token == null || token.length() < MIN_TOKEN_LENGTH) {
            throw new IllegalArgumentException("API 토큰은 " + MIN_TOKEN_LENGTH + "자 이상이어야 합니다.");
        }
        HttpServer server = HttpServer.create(new InetSocketAddress(host, port), 0);
        DashboardApi api = new DashboardApi(backend, token, server);
        server.createContext("/", api::handle);
        server.setExecutor(api.executor);
        server.start();
        return api;
    }

    public int port() {
        return server.getAddress().getPort();
    }

    public void stop() {
        server.stop(0);
        executor.shutdownNow();
    }

    // ------------------------------------------------------------------ handling

    private void handle(HttpExchange exchange) throws IOException {
        try {
            Reply result = route(exchange);
            send(exchange, 200, result);
        } catch (ApiException e) {
            JsonObject error = new JsonObject();
            error.addProperty("error", e.code);
            error.addProperty("message", e.getMessage());
            JsonArray problems = new JsonArray();
            e.problems.forEach(problems::add);
            error.add("problems", problems);
            send(exchange, e.status, Reply.json(error));
        } catch (Exception e) {
            LOGGER.error("대시보드 API 처리 실패 ({} {})", exchange.getRequestMethod(), exchange.getRequestURI().getPath(), e);
            JsonObject error = new JsonObject();
            error.addProperty("error", "internal");
            error.addProperty("message", "봇에서 요청을 처리하지 못했어요.");
            error.add("problems", new JsonArray());
            send(exchange, 500, Reply.json(error));
        } finally {
            exchange.close();
        }
    }

    private Reply route(HttpExchange exchange) throws ApiException, IOException {
        if (!authorized(exchange.getRequestHeaders().getFirst("Authorization"))) {
            throw new ApiException(401, "unauthorized", "API 토큰이 올바르지 않아요.");
        }
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();

        if (path.equals("/api/meta")) {
            requireMethod(method, "GET");
            return Reply.json(backend.meta());
        }

        Matcher matcher = USER_GUILDS.matcher(path);
        if (matcher.matches()) {
            requireMethod(method, "GET");
            return Reply.json(backend.managedGuilds(parseId(matcher.group(1)),
                    parseIds(query(exchange.getRequestURI().getRawQuery()).get("administrator"))));
        }

        matcher = USER_CARD.matcher(path);
        if (matcher.matches()) {
            long userId = parseId(matcher.group(1));
            return switch (method) {
                case "GET" -> Reply.json(backend.card(userId));
                case "PUT" -> Reply.json(backend.updateCard(userId, readBody(exchange)));
                default -> throw new ApiException(405, "method_not_allowed", "지원하지 않는 요청 방식이에요.");
            };
        }

        matcher = USER_CARD_PREVIEW.matcher(path);
        if (matcher.matches()) {
            requireMethod(method, "GET");
            Map<String, String> query = query(exchange.getRequestURI().getRawQuery());
            return Reply.png(backend.cardPreview(parseId(matcher.group(1)),
                    query.get("theme"), query.get("accent"), query.get("banner")));
        }

        matcher = GUILD.matcher(path);
        if (matcher.matches()) {
            requireMethod(method, "GET");
            return Reply.json(backend.guild(parseId(matcher.group(1)), userId(exchange)));
        }

        matcher = GUILD_ACCESS.matcher(path);
        if (matcher.matches()) {
            long guildId = parseId(matcher.group(1));
            return switch (method) {
                case "GET" -> Reply.json(backend.access(guildId, userId(exchange)));
                case "PUT" -> Reply.json(backend.updateAccess(guildId, userId(exchange), readBody(exchange)));
                default -> throw new ApiException(405, "method_not_allowed", "지원하지 않는 요청 방식이에요.");
            };
        }

        matcher = GUILD_MEMBERS.matcher(path);
        if (matcher.matches()) {
            requireMethod(method, "GET");
            return Reply.json(backend.searchMembers(parseId(matcher.group(1)), userId(exchange),
                    query(exchange.getRequestURI().getRawQuery()).get("q")));
        }

        matcher = GUILD_TICKET.matcher(path);
        if (matcher.matches()) {
            long guildId = parseId(matcher.group(1));
            return switch (method) {
                case "GET" -> Reply.json(backend.ticket(guildId, userId(exchange)));
                case "PUT" -> Reply.json(backend.updateTicket(guildId, userId(exchange), readBody(exchange)));
                default -> throw new ApiException(405, "method_not_allowed", "지원하지 않는 요청 방식이에요.");
            };
        }

        matcher = GUILD_TICKET_PANEL.matcher(path);
        if (matcher.matches()) {
            requireMethod(method, "POST");
            return Reply.json(backend.postTicketPanel(parseId(matcher.group(1)), userId(exchange), readBody(exchange)));
        }

        matcher = GUILD_ROLES.matcher(path);
        if (matcher.matches()) {
            requireMethod(method, "POST");
            return Reply.json(backend.createRole(parseId(matcher.group(1)), userId(exchange), readBody(exchange)));
        }

        matcher = GUILD_SETTING.matcher(path);
        if (matcher.matches()) {
            requireMethod(method, "PUT");
            long guildId = parseId(matcher.group(1));
            long userId = userId(exchange);
            JsonObject body = readBody(exchange);
            return Reply.json(switch (matcher.group(2)) {
                case "log" -> backend.updateLog(guildId, userId, body);
                case "count-channel" -> backend.updateCountChannel(guildId, userId, body);
                default -> backend.updateInfoOthers(guildId, userId, body);
            });
        }

        throw new ApiException(404, "not_found", "없는 주소예요.");
    }

    private boolean authorized(@Nullable String header) {
        if (header == null || !header.startsWith("Bearer ")) {
            return false;
        }
        byte[] given = header.substring("Bearer ".length()).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(given, token);
    }

    private static void requireMethod(String actual, String expected) throws ApiException {
        if (!expected.equals(actual)) {
            throw new ApiException(405, "method_not_allowed", "지원하지 않는 요청 방식이에요.");
        }
    }

    private static long userId(HttpExchange exchange) throws ApiException {
        String header = exchange.getRequestHeaders().getFirst("X-User-Id");
        if (header == null || !header.matches("[0-9]{1,20}")) {
            throw ApiException.badRequest("X-User-Id 헤더가 필요해요.");
        }
        return parseId(header);
    }

    private static long parseId(String value) throws ApiException {
        try {
            return Long.parseUnsignedLong(value);
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("ID 형식이 잘못됐어요.");
        }
    }

    /** 쉼표로 구분한 ID 목록. 없으면 비어 있습니다. */
    private static Set<Long> parseIds(@Nullable String value) throws ApiException {
        Set<Long> ids = new HashSet<>();
        if (value != null && !value.isEmpty()) {
            for (String id : value.split(",")) {
                ids.add(parseId(id));
            }
        }
        return ids;
    }

    /** 주소 뒤의 {@code a=1&b=2}를 읽습니다. 같은 이름이 여러 번 나오면 처음 것 */
    private static Map<String, String> query(@Nullable String raw) {
        Map<String, String> values = new HashMap<>();
        if (raw == null) {
            return values;
        }
        for (String pair : raw.split("&")) {
            int split = pair.indexOf('=');
            if (split <= 0) {
                continue;
            }
            try {
                values.putIfAbsent(URLDecoder.decode(pair.substring(0, split), StandardCharsets.UTF_8),
                        URLDecoder.decode(pair.substring(split + 1), StandardCharsets.UTF_8));
            } catch (IllegalArgumentException e) {
                // 잘못된 % 표기는 없는 값으로 봄
            }
        }
        return values;
    }

    private static JsonObject readBody(HttpExchange exchange) throws ApiException, IOException {
        byte[] bytes;
        try (InputStream in = exchange.getRequestBody()) {
            bytes = in.readNBytes(MAX_BODY_BYTES + 1);
        }
        if (bytes.length > MAX_BODY_BYTES) {
            throw new ApiException(413, "too_large", "요청이 너무 커요.");
        }
        try {
            JsonElement element = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8));
            if (!element.isJsonObject()) {
                throw ApiException.badRequest("요청 본문은 JSON 객체여야 해요.");
            }
            return element.getAsJsonObject();
        } catch (JsonParseException e) {
            throw ApiException.badRequest("요청 본문이 올바른 JSON이 아니에요.");
        }
    }

    private static void send(HttpExchange exchange, int status, Reply reply) throws IOException {
        byte[] bytes = reply.bytes();
        exchange.getResponseHeaders().set("Content-Type", reply.contentType());
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
