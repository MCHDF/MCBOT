package me.mchdf.mcbot.dashboard;

import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import me.mchdf.mcbot.log.LogCategory;
import me.mchdf.mcbot.log.LogConfig;
import me.mchdf.mcbot.log.LogConfig.CategorySettings;
import me.mchdf.mcbot.log.LogEvent;

/**
 * {@link LogConfig}와 대시보드 JSON 사이의 변환.
 * <p>
 * 채널 ID는 JavaScript 숫자 범위를 넘으므로 항상 문자열로 주고받습니다.
 */
public final class LogConfigJson {

    /** 카테고리 하나에 지정할 수 있는 제외 채널 수 */
    public static final int MAX_EXCLUDED_CHANNELS = 25;

    private LogConfigJson() {
    }

    public static JsonObject toJson(LogConfig config) {
        JsonObject json = new JsonObject();
        json.addProperty("defaultChannelId", idOrNull(config.defaultChannelId()));
        JsonObject categories = new JsonObject();
        for (LogCategory category : LogCategory.values()) {
            CategorySettings settings = config.get(category);
            JsonObject item = new JsonObject();
            item.addProperty("enabled", settings.enabled());
            item.addProperty("channelId", idOrNull(settings.channelId()));
            JsonArray events = new JsonArray();
            // 카테고리에 정의된 순서대로 내보내 화면 순서가 흔들리지 않게 함
            category.events().stream().filter(settings.events()::contains).forEach(event -> events.add(event.key));
            item.add("events", events);
            JsonArray excluded = new JsonArray();
            settings.excludedChannels().forEach(id -> excluded.add(Long.toUnsignedString(id)));
            item.add("excludedChannels", excluded);
            item.addProperty("ignoreBots", settings.ignoreBots());
            categories.add(category.key, item);
        }
        json.add("categories", categories);
        return json;
    }

    /**
     * 요청 본문을 설정으로 읽습니다. 본문에 없는 카테고리는 {@code current}의 값을 그대로 둡니다.
     *
     * @throws ApiException 형식이 잘못됐을 때 (400)
     */
    public static LogConfig fromJson(JsonObject json, LogConfig current) throws ApiException {
        if (!json.has("defaultChannelId")) {
            throw ApiException.badRequest("defaultChannelId가 없어요.");
        }
        LogConfig config = current.withDefaultChannel(readId(json.get("defaultChannelId"), "defaultChannelId"));

        JsonElement categoriesElement = json.get("categories");
        if (categoriesElement == null || !categoriesElement.isJsonObject()) {
            throw ApiException.badRequest("categories가 없어요.");
        }
        JsonObject categories = categoriesElement.getAsJsonObject();
        for (String key : categories.keySet()) {
            LogCategory category = LogCategory.fromKey(key);
            if (category == null) {
                throw ApiException.badRequest("알 수 없는 로그 카테고리예요: " + key);
            }
            JsonElement item = categories.get(key);
            if (!item.isJsonObject()) {
                throw ApiException.badRequest(key + " 카테고리 설정의 형식이 잘못됐어요.");
            }
            config = config.with(category, readCategory(category, item.getAsJsonObject()));
        }
        return config;
    }

    private static CategorySettings readCategory(LogCategory category, JsonObject json) throws ApiException {
        boolean enabled = readBoolean(json, "enabled", category.key);
        Long channelId = readId(json.get("channelId"), category.key + ".channelId");

        Set<LogEvent> events = EnumSet.noneOf(LogEvent.class);
        for (JsonElement element : readArray(json, "events", category.key)) {
            LogEvent event = isString(element) ? LogEvent.fromKey(element.getAsString()) : null;
            if (event == null || event.category != category) {
                throw ApiException.badRequest(category.key + " 카테고리에 없는 이벤트예요: " + element);
            }
            events.add(event);
        }

        Set<Long> excluded = new LinkedHashSet<>();
        for (JsonElement element : readArray(json, "excludedChannels", category.key)) {
            Long id = readId(element, category.key + ".excludedChannels");
            if (id == null) {
                throw ApiException.badRequest(category.key + ".excludedChannels에 빈 값이 있어요.");
            }
            excluded.add(id);
        }
        if (!excluded.isEmpty() && !category.supportsExclusions()) {
            throw ApiException.badRequest(category.key + " 카테고리는 제외 채널을 지원하지 않아요.");
        }
        if (excluded.size() > MAX_EXCLUDED_CHANNELS) {
            throw ApiException.badRequest("제외 채널은 " + MAX_EXCLUDED_CHANNELS + "개까지 지정할 수 있어요.");
        }

        // 봇 무시를 끌 수 없는 카테고리(메시지)는 항상 켜 둠
        boolean ignoreBots = !category.botsToggleable || readBoolean(json, "ignoreBots", category.key);
        return new CategorySettings(enabled, channelId, events, excluded, ignoreBots);
    }

    // ------------------------------------------------------------------ helpers

    static @Nullable String idOrNull(@Nullable Long id) {
        return id == null ? null : Long.toUnsignedString(id);
    }

    /** 문자열로 된 ID를 읽습니다. JSON null이면 null */
    static @Nullable Long readId(@Nullable JsonElement element, String name) throws ApiException {
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (isString(element)) {
            String value = element.getAsString();
            if (value.matches("[0-9]{1,20}")) {
                try {
                    return Long.parseUnsignedLong(value);
                } catch (NumberFormatException ignored) {
                    // 아래에서 오류로 처리
                }
            }
        }
        throw ApiException.badRequest(name + "의 ID 형식이 잘못됐어요.");
    }

    private static boolean readBoolean(JsonObject json, String name, String owner) throws ApiException {
        JsonElement element = json.get(name);
        if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isBoolean()) {
            throw ApiException.badRequest(owner + "." + name + "는 true 또는 false여야 해요.");
        }
        return element.getAsBoolean();
    }

    private static JsonArray readArray(JsonObject json, String name, String owner) throws ApiException {
        JsonElement element = json.get(name);
        if (element == null || !element.isJsonArray()) {
            throw ApiException.badRequest(owner + "." + name + "는 배열이어야 해요.");
        }
        return element.getAsJsonArray();
    }

    private static boolean isString(JsonElement element) {
        return element.isJsonPrimitive() && element.getAsJsonPrimitive().isString();
    }
}
