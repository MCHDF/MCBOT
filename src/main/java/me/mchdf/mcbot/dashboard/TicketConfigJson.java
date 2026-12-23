package me.mchdf.mcbot.dashboard;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import me.mchdf.mcbot.ticket.TicketButton;
import me.mchdf.mcbot.ticket.TicketConfig;

/**
 * {@link TicketConfig}와 대시보드 JSON 사이의 변환. 값이 알맞은지는 {@link TicketSettingsService}가 확인합니다.
 * <p>
 * 역할 · 채널 · 버튼의 ID는 JavaScript 숫자 범위를 넘으므로 항상 문자열로 주고받습니다.
 */
final class TicketConfigJson {

    private static final String OWNER = "ticket";

    private TicketConfigJson() {
    }

    /**
     * @param roleIds 고를 수 있는 역할 (화면 순서). 역할 목록은 이 순서로 내보내 저장할 때마다 순서가 흔들리지 않게 하고,
     *                여기 없는(삭제된) 역할은 뺍니다.
     */
    static JsonObject toJson(TicketConfig config, List<Long> roleIds) {
        JsonObject json = new JsonObject();
        json.addProperty("enabled", config.enabled());
        json.addProperty("panelTitle", config.panelTitle());
        json.addProperty("panelDescription", config.panelDescription());
        JsonArray buttons = new JsonArray();
        for (TicketButton button : config.buttons()) {
            JsonObject item = new JsonObject();
            item.addProperty("id", button.id() == TicketButton.NEW ? null : Long.toUnsignedString(button.id()));
            item.addProperty("enabled", button.enabled());
            item.addProperty("label", button.label());
            item.addProperty("emoji", button.emoji());
            item.addProperty("ticketTitle", button.ticketTitle());
            item.addProperty("ticketMessage", button.ticketMessage());
            item.add("mentionRoleIds", ids(button.mentionRoleIds(), roleIds));
            buttons.add(item);
        }
        json.add("buttons", buttons);
        json.addProperty("categoryId", LogConfigJson.idOrNull(config.categoryId()));
        json.addProperty("logChannelId", LogConfigJson.idOrNull(config.logChannelId()));
        json.add("creatorRoleIds", ids(config.creatorRoleIds(), roleIds));
        json.add("staffRoleIds", ids(config.staffRoleIds(), roleIds));
        return json;
    }

    private static JsonArray ids(Collection<Long> selected, List<Long> order) {
        JsonArray ids = new JsonArray();
        order.stream().filter(selected::contains).forEach(id -> ids.add(Long.toUnsignedString(id)));
        return ids;
    }

    /**
     * 요청 본문을 설정으로 읽습니다. 글은 앞뒤 공백을 떼고, 안내문을 올린 곳(panel)은 {@code current}의 값을 그대로 둡니다.
     * {@code current}에 없는 버튼 번호(지워졌거나 다른 서버의 버튼)는 새 버튼으로 봅니다.
     *
     * @throws ApiException 형식이 잘못됐을 때 (400)
     */
    static TicketConfig fromJson(JsonObject json, TicketConfig current) throws ApiException {
        List<TicketButton> buttons = new ArrayList<>();
        for (JsonElement element : LogConfigJson.readArray(json, "buttons", OWNER)) {
            if (!element.isJsonObject()) {
                throw ApiException.badRequest("버튼의 형식이 잘못됐어요.");
            }
            buttons.add(readButton(element.getAsJsonObject(), current));
        }
        return new TicketConfig(LogConfigJson.readBoolean(json, "enabled", OWNER),
                readText(json, "panelTitle"), readText(json, "panelDescription"), buttons,
                LogConfigJson.readId(json.get("categoryId"), "categoryId"),
                LogConfigJson.readId(json.get("logChannelId"), "logChannelId"),
                readIds(json, "creatorRoleIds"), readIds(json, "staffRoleIds"), current.panel());
    }

    private static TicketButton readButton(JsonObject json, TicketConfig current) throws ApiException {
        Long id = LogConfigJson.readId(json.get("id"), "버튼");
        TicketButton existing = id == null ? null : current.button(id);
        // 이 값을 모르는 예전 웹이 저장할 때는 꺼 둔 버튼이 다시 켜지지 않게 한다.
        boolean enabled = json.has("enabled") ? LogConfigJson.readBoolean(json, "enabled", OWNER) : existing == null || existing.enabled();
        return new TicketButton(existing == null ? TicketButton.NEW : existing.id(), enabled,
                readText(json, "label"), readEmoji(json.get("emoji")),
                readText(json, "ticketTitle"), readText(json, "ticketMessage"), readIds(json, "mentionRoleIds"),
                existing == null ? null : existing.legacyType());
    }

    private static @Nullable String readEmoji(@Nullable JsonElement element) throws ApiException {
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (!LogConfigJson.isString(element)) {
            throw ApiException.badRequest("emoji는 문자열이어야 해요.");
        }
        String emoji = element.getAsString().strip();
        return emoji.isEmpty() ? null : emoji;
    }

    /** 문자열을 읽고 앞뒤 공백을 뗍니다. */
    static String readText(JsonObject json, String name) throws ApiException {
        JsonElement element = json.get(name);
        if (element == null || !LogConfigJson.isString(element)) {
            throw ApiException.badRequest(name + "은(는) 문자열이어야 해요.");
        }
        return element.getAsString().strip();
    }

    private static Set<Long> readIds(JsonObject json, String name) throws ApiException {
        Set<Long> ids = new HashSet<>();
        for (JsonElement element : LogConfigJson.readArray(json, name, OWNER)) {
            Long id = LogConfigJson.readId(element, name);
            if (id == null) {
                throw ApiException.badRequest(name + "에 빈 값이 있어요.");
            }
            ids.add(id);
        }
        return ids;
    }
}
