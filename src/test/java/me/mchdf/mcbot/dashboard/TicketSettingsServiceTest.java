package me.mchdf.mcbot.dashboard;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;

import me.mchdf.mcbot.dashboard.DashboardAccess.Viewer;
import me.mchdf.mcbot.ticket.TicketButton;
import me.mchdf.mcbot.ticket.TicketConfig;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.emoji.RichCustomEmoji;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TicketSettingsServiceTest {

    private static final TicketConfig NONE = TicketConfig.defaults();

    private final FakeGuild fake = new FakeGuild()
            .role(10, "문의").role(11, "담당", false, true).role(12, "봇 역할", true, false).role(1, "@everyone")
            .category(100, "지원").text(101, "지원/기록", 100)
            .category(110, "비밀").text(111, "비밀/운영", 110)
            .voice(120, "음성").thread(130, "스레드").hide(110, 111);

    private static TicketButton button(long id, String label, String emoji, Set<Long> mentions) {
        return new TicketButton(id, true, label, emoji, "열렸어요", "안내", mentions, null);
    }

    private static TicketConfig config(boolean enabled, List<TicketButton> buttons, Long categoryId, Long logChannelId,
                                       Set<Long> creators, Set<Long> staff) {
        return new TicketConfig(enabled, "제목", "내용", buttons, categoryId, logChannelId, creators, staff, null);
    }

    private static TicketConfig config(Long categoryId, Long logChannelId) {
        return config(true, List.of(button(0, "문의", null, Set.of())), categoryId, logChannelId, Set.of(), Set.of());
    }

    private static TicketConfig validate(Viewer viewer, TicketConfig current, TicketConfig wanted) throws ApiException {
        return TicketSettingsService.validate(viewer, current, wanted, id -> null);
    }

    private static List<String> problems(Viewer viewer, TicketConfig current, TicketConfig wanted) {
        ApiException error = assertThrows(ApiException.class, () -> validate(viewer, current, wanted));
        assertEquals(422, error.status);
        return error.problems;
    }

    // ------------------------------------------------------------------ 이모지

    @Test
    void acceptsSingleUnicodeEmoji() {
        for (String emoji : List.of("📩", "🖌️", "❤", "❤️", "👍🏽", "☝🏻", "👨‍👩‍👧‍👦", "🏃🏽‍♀️‍➡️", "❤️‍🔥", "👩🏽‍❤️‍💋‍👨🏻",
                "🏳️‍🌈", "👁️‍🗨️", "🇰🇷", "1️⃣", "#️⃣",
                "\uD83C\uDFF4\uDB40\uDC67\uDB40\uDC62\uDB40\uDC65\uDB40\uDC6E\uDB40\uDC67\uDB40\uDC7F")) {
            assertEquals(emoji, TicketSettingsService.resolveEmoji(emoji, id -> null), emoji);
        }
    }

    @Test
    void rejectsAnythingElseAsEmoji() {
        for (String text : List.of("a", "1", "문", "📩📩", "📩a", "a📩", "🇰", "🇰🇷🇰", "❤\u0301", ":smile:", "U+1F602", "<:a:>",
                "👨" + "\u200D👨".repeat(100))) {
            assertNull(TicketSettingsService.resolveEmoji(text, id -> null), text);
        }
    }

    @Test
    void customEmojiMustBeUsableByTheBot() {
        assertEquals("<a:now:123>", TicketSettingsService.resolveEmoji("<:before:123>", id -> id == 123 ? emoji(true) : null));
        assertNull(TicketSettingsService.resolveEmoji("<:before:123>", id -> emoji(false)));
        assertNull(TicketSettingsService.resolveEmoji("<:before:124>", id -> null));
    }

    private static RichCustomEmoji emoji(boolean available) {
        return FakeGuild.stub(RichCustomEmoji.class, (method, args) -> switch (method) {
            case "isAvailable" -> available;
            case "getAsMention" -> "<a:now:123>";
            default -> throw new UnsupportedOperationException(method);
        });
    }

    // ------------------------------------------------------------------ 글 · 버튼 · 역할

    @Test
    void acceptsValidSettings() throws Exception {
        TicketConfig wanted = config(true, List.of(button(0, "문의", "📩", Set.of(10L))), 100L, 101L, Set.of(10L), Set.of(11L));
        assertEquals(wanted, validate(fake.owner(), NONE, wanted));
        assertEquals(wanted, validate(fake.grant(0, Permission.ADMINISTRATOR).viewer(), NONE, wanted));
    }

    @Test
    void collectsAllProblemsAtOnce() {
        TicketConfig wanted = new TicketConfig(true, "", "가".repeat(TicketConfig.MAX_TEXT_LENGTH + 1),
                List.of(button(0, "좋음", null, Set.of()), new TicketButton(0, true, "신고", "글자", "", "안내", Set.of(12L, 77L), null)),
                null, null, Set.of(1L), Set.of(), null);
        List<String> problems = problems(fake.owner(), NONE, wanted);
        assertEquals(7, problems.size(), problems.toString());
        assertEquals(4, problems.stream().filter(problem -> problem.startsWith("2번째 버튼(신고): ")).count());
        assertFalse(problems.stream().anyMatch(problem -> problem.startsWith("1번째")));
    }

    @Test
    void lengthsAreCountedLikeDiscord() throws Exception {
        // 이모지 하나는 UTF-16으로 두 글자
        TicketConfig fits = config(true, List.of(button(0, "📩".repeat(40), null, Set.of())), null, null, Set.of(), Set.of());
        assertEquals(fits, validate(fake.owner(), NONE, fits));
        TicketConfig tooLong = config(true, List.of(button(0, "📩".repeat(40) + "a", null, Set.of())), null, null, Set.of(), Set.of());
        assertEquals(List.of("1번째 버튼: 이름은(는) 80자까지 쓸 수 있어요. (지금 81자)"), problems(fake.owner(), NONE, tooLong));
    }

    @Test
    void limitsTheNumberOfButtons() throws Exception {
        List<TicketButton> six = new ArrayList<>();
        IntStream.range(0, 6).forEach(i -> six.add(button(0, "버튼" + i, null, Set.of())));
        assertEquals(1, problems(fake.owner(), NONE, config(true, six, null, null, Set.of(), Set.of())).size());
        assertEquals(1, problems(fake.owner(), NONE, config(true, List.of(), null, null, Set.of(), Set.of())).size());
        // 꺼 두면 버튼이 없어도 됨
        validate(fake.owner(), NONE, config(false, List.of(), null, null, Set.of(), Set.of()));
    }

    @Test
    void rejectsTheSameButtonTwice() {
        TicketConfig wanted = config(true, List.of(button(5, "a", null, Set.of()), button(5, "b", null, Set.of())), null, null, Set.of(), Set.of());
        assertEquals(1, problems(fake.owner(), NONE, wanted).size());
    }

    @Test
    void storedRolesThatWereDeletedAreDropped() throws Exception {
        TicketConfig stored = config(true, List.of(button(5, "a", null, Set.of(77L))), null, null, Set.of(10L), Set.of(78L));
        TicketConfig result = validate(fake.owner(), stored, stored);
        assertEquals(Set.of(), result.buttons().get(0).mentionRoleIds());
        assertEquals(Set.of(), result.staffRoleIds());
        assertEquals(Set.of(10L), result.creatorRoleIds());
        // 저장된 적 없는 역할은 새로 고르다 잘못된 것
        assertEquals(2, problems(fake.owner(), NONE, stored).size());
    }

    @Test
    void limitsTheNumberOfRoles() {
        Set<Long> many = new HashSet<>();
        for (long id = 1000; id <= 1000 + TicketConfig.MAX_MENTION_ROLES; id++) {
            fake.role(id, "역할" + id);
            many.add(id);
        }
        TicketConfig wanted = config(true, List.of(button(0, "a", null, many)), null, null, many, Set.of());
        assertEquals(List.of("1번째 버튼(a): 멘션할 역할은 10개까지 고를 수 있어요."), problems(fake.owner(), NONE, wanted));
    }

    // ------------------------------------------------------------------ 채널

    @Test
    void newlyPickedChannelsMustBeVisible() throws Exception {
        List<String> hidden = problems(fake.viewer(), NONE, config(110L, 111L));
        // 볼 수 없는 채널과 없는 채널은 구분되지 않아야 하고, 이름도 드러나지 않아야 한다.
        assertEquals(hidden, problems(fake.viewer(), NONE, config(998L, 999L)));
        assertEquals(hidden, problems(fake.viewer(), NONE, config(130L, 130L)));
        // 고를 수 없는 채널 둘, 기록 채널은 관리자만
        assertEquals(3, hidden.size());
        assertFalse(hidden.toString().contains("비밀"));

        validate(fake.owner(), NONE, config(110L, 111L));
        validate(fake.viewer(), config(110L, 111L), config(110L, 111L));
    }

    @Test
    void storedChannelsDoNotLeakTheirName() {
        fake.botLacks(110, Permission.MANAGE_PERMISSIONS).botLacks(111, Permission.MANAGE_THREADS);
        assertEquals(List.of("티켓 카테고리: 봇에게 볼 수 없는 카테고리의 권한 관리하기 권한이 없어요.",
                        "기록 채널: 봇에게 볼 수 없는 채널의 스레드 관리하기 권한이 없어요."),
                problems(fake.viewer(), config(110L, 111L), config(110L, 111L)));
    }

    @Test
    void channelsMustHaveTheRightType() {
        assertEquals(2, problems(fake.owner(), NONE, config(101L, 100L)).size());
        assertEquals(1, problems(fake.owner(), NONE, config(null, 120L)).size());
    }

    @Test
    void deletedStoredChannelsOnlyBlockWhileEnabled() throws Exception {
        TicketConfig stored = config(500L, 501L);
        assertEquals(2, problems(fake.owner(), stored, stored).size());
        validate(fake.owner(), stored, config(false, List.of(), 500L, 501L, Set.of(), Set.of()));
    }

    @Test
    void botNeedsPermissionsOnlyWhileEnabled() throws Exception {
        fake.botLacks(0, Permission.MANAGE_ROLES).botLacks(101, Permission.CREATE_PUBLIC_THREADS, Permission.MESSAGE_HISTORY);
        assertEquals(List.of("티켓 카테고리: 봇에게 이 서버의 역할 관리하기 권한이 없어요.",
                        "기록 채널: 봇에게 #지원/기록 채널의 공개 스레드 만들기, 메시지 기록 보기 권한이 없어요."),
                problems(fake.owner(), NONE, config(null, 101L)));
        // 카테고리를 고르면 그 카테고리의 권한만 본다.
        validate(fake.owner(), NONE, config(100L, null));
        validate(fake.owner(), NONE, config(false, List.of(), null, 101L, Set.of(), Set.of()));
    }

    @Test
    void panelNeedsSavedSettingsAndAVisibleTextChannel() throws Exception {
        TicketConfig ready = config(true, List.of(button(5, "a", null, Set.of())), null, null, Set.of(), Set.of());
        assertEquals(List.of("회원님에게 #지원/기록 채널의 메시지 보내기 권한이 없어요."), panelProblems(ready, 101));
        fake.grant(101, Permission.MESSAGE_SEND);
        assertEquals(101, TicketSettingsService.checkPanel(fake.viewer(), ready, 101).getIdLong());
        assertEquals(111, TicketSettingsService.checkPanel(fake.owner(), ready, 111).getIdLong());
        assertEquals(panelProblems(ready, 111), panelProblems(ready, 999));
        panelProblems(ready, 120);
        panelProblems(NONE, 101);
        panelProblems(config(true, List.of(), null, null, Set.of(), Set.of()), 101);
        // 새로 올리면 이전 안내문이 지워지므로 그 채널도 확인
        assertEquals(1, panelProblems(ready.withPanel(new TicketConfig.Panel(111, 1)), 101).size());
        assertEquals(101, TicketSettingsService.checkPanel(fake.viewer(), ready.withPanel(new TicketConfig.Panel(999, 1)), 101).getIdLong());
        fake.botLacks(101, Permission.MESSAGE_EMBED_LINKS);
        assertEquals(List.of("봇에게 #지원/기록 채널의 링크 첨부 권한이 없어요."), panelProblems(ready, 101));
    }

    private List<String> panelProblems(TicketConfig config, long channelId) {
        ApiException error = assertThrows(ApiException.class, () -> TicketSettingsService.checkPanel(fake.viewer(), config, channelId));
        assertEquals(422, error.status);
        return error.problems;
    }

    // ------------------------------------------------------------------ 접속자 자신의 권한

    private static final TicketConfig STORED = config(true,
            List.of(button(5, "문의", "📩", Set.of(10L, 77L)), button(6, "신고", null, Set.of())), 110L, 111L, Set.of(10L), Set.of(11L, 78L));

    @Test
    void unchangedSettingsCanBeSavedWithoutPermissions() throws Exception {
        // 삭제된 역할(77, 78)이 빠지는 것은 바꾼 것으로 보지 않는다.
        validate(fake.viewer(), STORED.withPanel(new TicketConfig.Panel(111, 1)), STORED);
        // 티켓이나 버튼 끄기, 만들 수 있는 역할, 열린 티켓의 문구
        validate(fake.viewer(), STORED.withPanel(new TicketConfig.Panel(111, 1)), config(false,
                List.of(new TicketButton(5, false, "문의", "📩", "새 제목", "새 안내", Set.of(10L), null), button(6, "신고", null, Set.of())),
                110L, 111L, Set.of(), Set.of(11L)));
    }

    @Test
    void onlyAdministratorsDecideWhoSeesTickets() throws Exception {
        TicketConfig wanted = config(true, List.of(button(6, "신고", null, Set.of(10L)), button(5, "문의", "📩", Set.of()),
                button(0, "새 버튼", null, Set.of(11L))), 110L, null, Set.of(10L), Set.of(10L));
        assertEquals(5, problems(fake.viewer(), STORED, wanted).size());
        validate(fake.owner(), STORED, wanted);
        validate(fake.viewer(), STORED, config(true, List.of(button(6, "신고", null, Set.of()), button(0, "새 버튼", null, Set.of())),
                110L, 111L, Set.of(10L), Set.of(11L)));
        fake.grant(0, Permission.ADMINISTRATOR);
        validate(fake.viewer(), STORED, wanted);
    }

    @Test
    void categoryNeedsTheViewersOwnPermission() throws Exception {
        assertEquals(1, problems(fake.viewer(), NONE, config(100L, null)).size());
        assertEquals(1, problems(fake.viewer(), config(110L, null), config(null, null)).size());
        fake.grant(0, Permission.MANAGE_CHANNEL).grant(100, Permission.MANAGE_CHANNEL);
        validate(fake.viewer(), NONE, config(100L, null));
        validate(fake.viewer(), config(110L, null), config(null, null));
    }

    @Test
    void postedPanelNeedsTheViewersOwnPermission() throws Exception {
        TicketConfig wanted = new TicketConfig(true, "새 제목", STORED.panelDescription(), STORED.buttons(), 110L, 111L,
                STORED.creatorRoleIds(), STORED.staffRoleIds(), null);
        validate(fake.viewer(), STORED, wanted);
        List<String> hidden = problems(fake.viewer(), STORED.withPanel(new TicketConfig.Panel(111, 1)), wanted);
        assertEquals(List.of("올려 둔 안내문: 회원님에게 볼 수 없는 채널의 메시지 보내기 권한이 있어야 바꿀 수 있어요."), hidden);
        TicketConfig posted = STORED.withPanel(new TicketConfig.Panel(101, 1));
        TicketConfig swapped = config(true, List.of(STORED.buttons().get(1), STORED.buttons().get(0)), 110L, 111L, Set.of(10L), Set.of(11L));
        assertEquals(1, problems(fake.viewer(), posted, wanted).size());
        assertEquals(1, problems(fake.viewer(), posted, swapped).size());
        fake.grant(101, Permission.MESSAGE_SEND);
        validate(fake.viewer(), posted, wanted);
        validate(fake.viewer(), posted, swapped);
    }

    @Test
    void creatingRolesNeedsBothTheBotAndTheViewer() {
        assertFalse(TicketSettingsService.toJson(fake.viewer(), NONE, null).get("canCreateRoles").getAsBoolean());
        assertTrue(TicketSettingsService.toJson(fake.owner(), NONE, null).get("canCreateRoles").getAsBoolean());
        fake.grant(0, Permission.MANAGE_ROLES);
        assertTrue(TicketSettingsService.toJson(fake.viewer(), NONE, null).get("canCreateRoles").getAsBoolean());
    }

    // ------------------------------------------------------------------ 응답 · 역할 만들기

    @Test
    void responseHasSelectableRolesAndPanelLink() {
        fake.botLacks(0, Permission.MESSAGE_MENTION_EVERYONE, Permission.MANAGE_ROLES);
        JsonObject json = TicketSettingsService.toJson(fake.owner(),
                config(null, null).withPanel(new TicketConfig.Panel(300, 400)), null);
        assertEquals(List.of("문의", "담당"), FakeGuild.names(json.getAsJsonArray("roles")));
        JsonObject role = json.getAsJsonArray("roles").get(0).getAsJsonObject();
        assertEquals("#00FF00", role.get("color").getAsString());
        assertFalse(role.get("mentionable").getAsBoolean());
        assertTrue(json.getAsJsonArray("roles").get(1).getAsJsonObject().get("mentionable").getAsBoolean());
        assertFalse(json.get("canCreateRoles").getAsBoolean());
        assertEquals("https://discord.com/channels/1/300/400", json.getAsJsonObject("panel").get("url").getAsString());
        assertEquals(JsonNull.INSTANCE, json.get("notice"));

        JsonObject never = TicketSettingsService.toJson(new FakeGuild().role(10, "문의").owner(), NONE, null);
        assertEquals(JsonNull.INSTANCE, never.get("panel"));
        assertTrue(never.getAsJsonArray("roles").get(0).getAsJsonObject().get("mentionable").getAsBoolean());
    }

    @Test
    void warnsWhenEveryCreatorRoleWasDeleted() {
        TicketConfig config = config(true, List.of(), null, null, Set.of(77L), Set.of());
        assertFalse(TicketSettingsService.toJson(fake.owner(), config, null).get("notice").isJsonNull());
    }

    @Test
    void readsRoleNames() throws Exception {
        assertEquals("문의 가능", TicketSettingsService.readRoleName(name("  문의 가능 ")));
        for (String bad : List.of("", "  ", "가".repeat(101), "@everyone", "a @here")) {
            assertEquals(422, assertThrows(ApiException.class, () -> TicketSettingsService.readRoleName(name(bad))).status, bad);
        }
        assertEquals(400, assertThrows(ApiException.class, () -> TicketSettingsService.readRoleName(new JsonObject())).status);
    }

    private static JsonObject name(String name) {
        JsonObject json = new JsonObject();
        json.addProperty("name", name);
        return json;
    }

    @Test
    void stopsWaitingAtTheDeadline() throws Exception {
        long soon = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(50);
        assertThrows(TimeoutException.class, () -> TicketSettingsService.within(soon, () -> {
            try {
                Thread.sleep(5_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return "늦음";
        }));
        long later = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        assertEquals("끝", TicketSettingsService.within(later, () -> "끝"));
        assertThrows(ExecutionException.class, () -> TicketSettingsService.within(later, () -> {
            throw new IllegalStateException("실패");
        }));
    }
}
