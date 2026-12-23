package me.mchdf.mcbot.dashboard;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.LongFunction;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import me.mchdf.mcbot.dashboard.DashboardAccess.Viewer;
import me.mchdf.mcbot.database.query.TicketConfigs;
import me.mchdf.mcbot.ticket.TicketButton;
import me.mchdf.mcbot.ticket.TicketConfig;
import me.mchdf.mcbot.ticket.TicketPanels;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.ISnowflake;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.channel.concrete.Category;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.emoji.RichCustomEmoji;

/** 대시보드의 티켓 화면: 설정 조회 · 저장, 안내문 올리기, 역할 만들기. */
final class TicketSettingsService {

    private static final Logger LOGGER = LoggerFactory.getLogger(TicketSettingsService.class);

    /** 웹 서버는 10초까지 기다리므로, 접근 확인부터 Discord 요청까지 모두 이 안에 끝냅니다. */
    private static final Duration REQUEST_BUDGET = Duration.ofSeconds(9);
    private static final Duration ROLE_TIMEOUT = Duration.ofSeconds(5);
    private static final int MAX_ROLE_NAME_LENGTH = 100;
    /** guild_ticket_buttons.emoji 컬럼의 길이 */
    private static final int MAX_EMOJI_LENGTH = 100;

    /** 티켓 채널을 만들고 안내문을 올리려면 필요한 권한. 카테고리를 골랐으면 그 카테고리에서 확인 */
    private static final List<Permission> CATEGORY_PERMISSIONS = List.of(Permission.MANAGE_CHANNEL,
            Permission.MANAGE_PERMISSIONS, Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND, Permission.MESSAGE_EMBED_LINKS);
    /** 카테고리가 없을 때. 채널의 "권한 관리하기"는 서버 설정에서 "역할 관리하기"로 보임 (같은 권한) */
    private static final List<Permission> SERVER_PERMISSIONS = List.of(Permission.MANAGE_CHANNEL,
            Permission.MANAGE_ROLES, Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND, Permission.MESSAGE_EMBED_LINKS);
    /** 대화 기록 스레드를 만들고 내용을 남기려면 필요한 권한 */
    private static final List<Permission> LOG_CHANNEL_PERMISSIONS = List.of(Permission.VIEW_CHANNEL,
            Permission.CREATE_PUBLIC_THREADS, Permission.MESSAGE_SEND_IN_THREADS, Permission.MESSAGE_ATTACH_FILES,
            Permission.MESSAGE_HISTORY, Permission.MANAGE_THREADS);
    private static final List<Permission> PANEL_PERMISSIONS =
            List.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND, Permission.MESSAGE_EMBED_LINKS);

    private static final String ADMINISTRATOR_ONLY = "서버 소유자나 관리자 권한이 있는 사람만 바꿀 수 있어요.";

    private static final Pattern CUSTOM_EMOJI = Pattern.compile("<a?:[A-Za-z0-9_]{1,32}:([0-9]{1,19})>");
    private static final String PICTOGRAPH = "\\p{IsExtended_Pictographic}\\x{FE0F}?[\\x{1F3FB}-\\x{1F3FF}]?\\x{FE0F}?";
    /** 유니코드 이모지 한 개. 그림(피부색 · 지역 깃발 · ZWJ로 이은 것 포함), 국기, 키캡(1️⃣) 순서 */
    private static final Pattern UNICODE_EMOJI = Pattern.compile(
            PICTOGRAPH + "(?:[\\x{E0020}-\\x{E007E}]+\\x{E007F})?(?:\\x{200D}" + PICTOGRAPH + ")*"
                    + "|[\\x{1F1E6}-\\x{1F1FF}]{2}"
                    + "|[0-9#*]\\x{FE0F}?\\x{20E3}");

    private final JDA jda;
    private final DashboardAccess access;

    TicketSettingsService(JDA jda, DashboardAccess access) {
        this.jda = jda;
        this.access = access;
    }

    // ------------------------------------------------------------------ 조회

    JsonObject ticket(long guildId, long userId) throws ApiException {
        Viewer viewer = access.viewer(guildId, userId);
        return toJson(viewer, load(guildId), null);
    }

    private static TicketConfig load(long guildId) throws ApiException {
        TicketConfig config = TicketConfigs.load(guildId);
        if (config == null) {
            throw new ApiException(503, "ticket_unavailable", "티켓 설정을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.");
        }
        return config;
    }

    /** @param notice 저장하거나 올리면서 생긴, 알려야 할 일 */
    static JsonObject toJson(Viewer viewer, TicketConfig config, @Nullable String notice) {
        Guild guild = viewer.guild();
        List<Role> selectable = guild.getRoles().stream().filter(DashboardAccess::isSelectable).toList();
        List<Long> roleIds = selectable.stream().map(ISnowflake::getIdLong).toList();
        if (notice == null && !config.creatorRoleIds().isEmpty() && roleIds.stream().noneMatch(config.creatorRoleIds()::contains)) {
            // 화면에는 "고른 역할 없음(누구나)"으로 보이지만 실제로는 관리자만 만들 수 있는 상태
            notice = "티켓을 만들 수 있게 고른 역할이 모두 삭제돼서 지금은 관리자만 티켓을 만들 수 있어요. "
                    + "역할을 다시 골라 저장해 주세요. 고르지 않고 저장하면 누구나 만들 수 있어요.";
        }

        JsonObject json = new JsonObject();
        json.add("settings", TicketConfigJson.toJson(config, roleIds));
        json.add("panel", panelJson(guild, config.panel()));
        boolean mentionsAll = mentionsAll(guild);
        JsonArray roles = new JsonArray();
        selectable.forEach(role -> roles.add(roleJson(role, mentionsAll)));
        json.add("roles", roles);
        json.addProperty("canCreateRoles",
                viewer.can(Permission.MANAGE_ROLES) && guild.getSelfMember().hasPermission(Permission.MANAGE_ROLES));
        json.addProperty("notice", notice);
        JsonObject limits = new JsonObject();
        limits.addProperty("buttons", TicketConfig.MAX_BUTTONS);
        limits.addProperty("label", TicketConfig.MAX_LABEL_LENGTH);
        limits.addProperty("title", TicketConfig.MAX_TITLE_LENGTH);
        limits.addProperty("text", TicketConfig.MAX_TEXT_LENGTH);
        limits.addProperty("roles", TicketConfig.MAX_ROLES);
        limits.addProperty("mentionRoles", TicketConfig.MAX_MENTION_ROLES);
        json.add("limits", limits);
        return json;
    }

    private static @Nullable JsonObject panelJson(Guild guild, @Nullable TicketConfig.Panel panel) {
        if (panel == null) {
            return null;
        }
        String channelId = Long.toUnsignedString(panel.channelId());
        JsonObject json = new JsonObject();
        json.addProperty("channelId", channelId);
        json.addProperty("url", "https://discord.com/channels/" + guild.getId() + "/" + channelId + "/"
                + Long.toUnsignedString(panel.messageId()));
        return json;
    }

    private static JsonObject roleJson(Role role, boolean mentionsAll) {
        JsonObject json = DashboardAccess.roleJson(role);
        json.addProperty("mentionable", mentionsAll || role.isMentionable());
        return json;
    }

    /** 봇이 멘션을 막아 둔 역할까지 멘션할 수 있는지 */
    private static boolean mentionsAll(Guild guild) {
        return guild.getSelfMember().hasPermission(Permission.MESSAGE_MENTION_EVERYONE);
    }

    // ------------------------------------------------------------------ 저장

    JsonObject update(long guildId, long userId, JsonObject body) throws ApiException {
        long deadline = deadline();
        Viewer viewer = access.viewer(guildId, userId);
        Guild guild = viewer.guild();
        TicketConfig current = load(guildId);
        TicketConfig requested = TicketConfigJson.fromJson(body, current);
        TicketConfig config = validate(viewer, current, requested, jda::getEmojiById);

        TicketConfig saved = TicketConfigs.save(guildId, config, userId);
        if (saved == null) {
            throw ApiException.saveFailed();
        }
        LOGGER.info("티켓 설정 저장 (guild {}, by {}, 대시보드) - 켜짐 {}, 버튼 {}개, 카테고리 {}, 기록 채널 {}, 만들 수 있는 역할 {}, 담당 역할 {}",
                guild.getId(), Long.toUnsignedString(userId), saved.enabled(), saved.buttons().size(),
                LogConfigJson.idOrNull(saved.categoryId()), LogConfigJson.idOrNull(saved.logChannelId()),
                saved.creatorRoleIds(), saved.staffRoleIds());

        List<String> notices = new ArrayList<>();
        if (!requested.creatorRoleIds().isEmpty() && saved.creatorRoleIds().isEmpty()) {
            notices.add("티켓을 만들 수 있게 고른 역할이 모두 삭제돼서, 이제 누구나 티켓을 만들 수 있어요.");
        }
        TicketConfig result = saved;
        try {
            result = within(deadline, () -> TicketPanels.refresh(guild, saved));
            if (saved.panel() != null && result.panel() == null) {
                notices.add("올려 둔 안내문이 Discord에서 지워졌어요. 안내문을 다시 올려 주세요.");
            }
        } catch (ExecutionException | TimeoutException e) {
            // 설정은 이미 저장됐으므로 실패로 돌려주지 않는다.
            LOGGER.warn("올려 둔 티켓 안내문을 고치지 못함 (guild {})", guild.getId(), e);
            notices.add("설정은 저장했지만 올려 둔 안내문을 고치지 못했어요. 봇의 채널 권한을 확인하고 안내문을 다시 올려 주세요.");
        }
        return toJson(viewer, result, notices.isEmpty() ? null : String.join(" ", notices));
    }

    /**
     * 저장 전 확인. 문제가 있으면 한 번에 모아 알립니다.
     *
     * @param emojis 봇이 쓸 수 있는 커스텀 이모지를 ID로 찾는 함수
     * @return 그대로 저장할 설정. 저장돼 있다가 삭제된 역할은 빠집니다.
     */
    static TicketConfig validate(Viewer viewer, TicketConfig current, TicketConfig wanted,
                                 LongFunction<RichCustomEmoji> emojis) throws ApiException {
        Guild guild = viewer.guild();
        List<String> problems = new ArrayList<>();
        Set<Long> storedRoles = new HashSet<>(current.creatorRoleIds());
        storedRoles.addAll(current.staffRoleIds());
        current.buttons().forEach(button -> storedRoles.addAll(button.mentionRoleIds()));

        checkText(wanted.panelTitle(), TicketConfig.MAX_TITLE_LENGTH, "안내문 제목", problems);
        checkText(wanted.panelDescription(), TicketConfig.MAX_TEXT_LENGTH, "안내문 내용", problems);

        if (wanted.buttons().size() > TicketConfig.MAX_BUTTONS) {
            problems.add("버튼은 " + TicketConfig.MAX_BUTTONS + "개까지 만들 수 있어요.");
        } else if (wanted.enabled() && wanted.buttons().isEmpty()) {
            problems.add("티켓을 켜려면 버튼을 하나 이상 만들어 주세요.");
        }
        List<TicketButton> buttons = new ArrayList<>();
        Set<Long> buttonIds = new HashSet<>();
        for (int i = 0; i < Math.min(wanted.buttons().size(), TicketConfig.MAX_BUTTONS); i++) {
            TicketButton button = wanted.buttons().get(i);
            String name = buttonName(i, button);
            if (button.id() != TicketButton.NEW && !buttonIds.add(button.id())) {
                problems.add(name + "같은 버튼이 두 번 들어 있어요. 새로 고친 뒤 다시 시도해 주세요.");
            }
            checkText(button.label(), TicketConfig.MAX_LABEL_LENGTH, name + "이름", problems);
            checkText(button.ticketTitle(), TicketConfig.MAX_TITLE_LENGTH, name + "티켓 제목", problems);
            checkText(button.ticketMessage(), TicketConfig.MAX_TEXT_LENGTH, name + "티켓 안내문", problems);
            String emoji = button.emoji() == null ? null : resolveEmoji(button.emoji(), emojis);
            if (button.emoji() != null && emoji == null) {
                problems.add(name + "쓸 수 없는 이모지예요. 이모지 하나만 넣거나, 봇이 들어가 있는 서버의 이모지를 써 주세요.");
            }
            Set<Long> mentions = checkRoles(guild, button.mentionRoleIds(), storedRoles,
                    TicketConfig.MAX_MENTION_ROLES, name + "멘션할 역할", problems);
            buttons.add(new TicketButton(button.id(), button.enabled(), button.label(), emoji, button.ticketTitle(), button.ticketMessage(),
                    mentions, button.legacyType()));
        }

        Set<Long> creators = checkRoles(guild, wanted.creatorRoleIds(), storedRoles, TicketConfig.MAX_ROLES, "티켓을 만들 수 있는 역할", problems);
        Set<Long> staff = checkRoles(guild, wanted.staffRoleIds(), storedRoles, TicketConfig.MAX_ROLES, "담당 역할", problems);
        checkCategory(viewer, current, wanted, problems);
        checkLogChannel(viewer, current, wanted, problems);
        checkOwnPermissions(viewer, current, wanted, buttons, staff, problems);

        if (!problems.isEmpty()) {
            throw ApiException.invalid(problems.stream().distinct().toList());
        }
        return new TicketConfig(wanted.enabled(), wanted.panelTitle(), wanted.panelDescription(), buttons,
                wanted.categoryId(), wanted.logChannelId(), creators, staff, wanted.panel());
    }

    /**
     * 봇이 대신 해 주는 일이므로, 이 사용자가 Discord에서 직접 할 수 없는 변경을 막습니다.
     * 바꾸지 않은 항목은 누가 정했든 그대로 저장할 수 있습니다.
     *
     * @param buttons 삭제된 역할을 뺀 버튼
     * @param staff   삭제된 역할을 뺀 담당 역할
     */
    private static void checkOwnPermissions(Viewer viewer, TicketConfig current, TicketConfig wanted, List<TicketButton> buttons,
                                            Set<Long> staff, List<String> problems) {
        Guild guild = viewer.guild();
        // 담당 역할 · 멘션할 역할은 남의 티켓을 볼 수 있게 되고, 기록 채널에는 모든 티켓의 대화가 남는다.
        if (!viewer.isAdministrator()) {
            if (!staff.equals(existing(guild, current.staffRoleIds()))) {
                problems.add("담당 역할은 " + ADMINISTRATOR_ONLY);
            }
            for (int i = 0; i < buttons.size(); i++) {
                TicketButton button = buttons.get(i);
                TicketButton before = button.id() == TicketButton.NEW ? null : current.button(button.id());
                if (!button.mentionRoleIds().equals(before == null ? Set.of() : existing(guild, before.mentionRoleIds()))) {
                    problems.add(buttonName(i, button) + "멘션할 역할은 " + ADMINISTRATOR_ONLY);
                }
            }
            if (!Objects.equals(wanted.logChannelId(), current.logChannelId())) {
                problems.add("기록 채널은 " + ADMINISTRATOR_ONLY);
            }
        }
        if (!Objects.equals(wanted.categoryId(), current.categoryId())) {
            Category category = wanted.categoryId() == null ? null : guild.getCategoryById(wanted.categoryId());
            if (wanted.categoryId() == null && !viewer.can(Permission.MANAGE_CHANNEL)) {
                problems.add("티켓 카테고리: 회원님에게 이 서버의 채널 관리하기 권한이 있어야 비워 둘 수 있어요.");
            } else if (category != null && viewer.canSee(category) && !viewer.can(category, Permission.MANAGE_CHANNEL)) {
                problems.add("티켓 카테고리: 회원님에게 " + category.getName() + " 카테고리의 채널 관리하기 권한이 있어야 고를 수 있어요.");
            }
        }
        if (changesPanel(current, wanted)) {
            checkPanelAccess(viewer, current, problems);
        }
    }

    private static Set<Long> existing(Guild guild, Set<Long> roleIds) {
        return roleIds.stream().filter(id -> guild.getRoleById(id) != null).collect(Collectors.toSet());
    }

    /** 올려 둔 안내문에 보이는 글이나 버튼이 달라지는지. 티켓이나 버튼을 켜고 끄는 것은 보지 않습니다. */
    private static boolean changesPanel(TicketConfig current, TicketConfig wanted) {
        return !wanted.panelTitle().equals(current.panelTitle())
                || !wanted.panelDescription().equals(current.panelDescription())
                || !panelButtons(wanted).equals(panelButtons(current));
    }

    private static List<List<Object>> panelButtons(TicketConfig config) {
        return config.buttons().stream()
                .map(button -> Arrays.<Object>asList(button.id(), button.label(), button.emoji())).toList();
    }

    /** 이미 올려 둔 안내문을 고치거나 지우려면 그 채널에 글을 쓸 수 있어야 합니다. */
    private static void checkPanelAccess(Viewer viewer, TicketConfig config, List<String> problems) {
        TextChannel channel = config.panel() == null ? null : viewer.guild().getTextChannelById(config.panel().channelId());
        if (channel != null && !viewer.can(channel, Permission.MESSAGE_SEND)) {
            problems.add("올려 둔 안내문: 회원님에게 " + viewer.nameOf(channel) + "의 메시지 보내기 권한이 있어야 바꿀 수 있어요.");
        }
    }

    /** 문제 문구 앞에 붙는 이름. 몇 번째 버튼인지와 라벨 */
    private static String buttonName(int index, TicketButton button) {
        boolean showLabel = !button.label().isEmpty() && button.label().length() <= TicketConfig.MAX_LABEL_LENGTH;
        return (index + 1) + "번째 버튼" + (showLabel ? "(" + button.label() + ")" : "") + ": ";
    }

    /** Discord가 세는 것처럼 UTF-16 길이로 확인합니다. */
    private static void checkText(String text, int max, String label, List<String> problems) {
        if (text.isEmpty()) {
            problems.add(label + "을(를) 입력해 주세요.");
        } else if (text.length() > max) {
            problems.add(label + "은(는) " + max + "자까지 쓸 수 있어요. (지금 " + text.length() + "자)");
        }
    }

    /**
     * 버튼에 넣을 수 있는 이모지인지 확인합니다.
     *
     * @return 저장할 이모지. 커스텀 이모지는 지금 이름으로 맞추고, 쓸 수 없으면 null
     */
    static @Nullable String resolveEmoji(String value, LongFunction<RichCustomEmoji> emojis) {
        if (value.length() > MAX_EMOJI_LENGTH) {
            return null;
        }
        Matcher custom = CUSTOM_EMOJI.matcher(value);
        if (custom.matches()) {
            RichCustomEmoji emoji = emojis.apply(Long.parseUnsignedLong(custom.group(1)));
            return emoji != null && emoji.isAvailable() ? emoji.getAsMention() : null;
        }
        return UNICODE_EMOJI.matcher(value).matches() ? value : null;
    }

    /** @return 지금 있는 역할만. 저장돼 있던 역할이 삭제된 것은 문제로 보지 않습니다. */
    private static Set<Long> checkRoles(Guild guild, Set<Long> wanted, Set<Long> stored, int max, String label, List<String> problems) {
        Set<Long> existing = new HashSet<>();
        for (long roleId : wanted) {
            Role role = guild.getRoleById(roleId);
            if (role != null) {
                existing.add(roleId);
                if (!DashboardAccess.isSelectable(role)) {
                    problems.add(label + ": " + role.getName() + " 역할은 고를 수 없어요.");
                }
            } else if (!stored.contains(roleId)) {
                problems.add(label + ": 찾을 수 없는 역할이 있어요. 새로 고친 뒤 다시 골라 주세요.");
            }
        }
        if (existing.size() > max) {
            problems.add(label + "은 " + max + "개까지 고를 수 있어요.");
        }
        return existing;
    }

    private static void checkCategory(Viewer viewer, TicketConfig current, TicketConfig wanted, List<String> problems) {
        Guild guild = viewer.guild();
        Long id = wanted.categoryId();
        if (id == null) {
            if (wanted.enabled()) {
                List<Permission> missing = SERVER_PERMISSIONS.stream()
                        .filter(permission -> !guild.getSelfMember().hasPermission(permission)).toList();
                if (!missing.isEmpty()) {
                    problems.add("티켓 카테고리: 봇에게 이 서버의 " + DashboardService.names(missing) + " 권한이 없어요.");
                }
            }
            return;
        }
        if (isHidden(viewer, current, id)) {
            problems.add("티켓 카테고리: " + DashboardAccess.HIDDEN_CHANNEL);
            return;
        }
        Category category = guild.getCategoryById(id);
        if (category == null) {
            // 저장해 둔 카테고리가 지워졌어도 티켓을 끄는 것은 막지 않는다.
            if (wanted.enabled() || guild.getGuildChannelById(id) != null) {
                problems.add("티켓 카테고리를 찾을 수 없어요. 다시 골라 주세요.");
            }
            return;
        }
        List<Permission> missing = DashboardService.missingPermissions(guild, category, CATEGORY_PERMISSIONS);
        if (wanted.enabled() && !missing.isEmpty()) {
            String name = viewer.canSee(category) ? category.getName() + " 카테고리" : "볼 수 없는 카테고리";
            problems.add("티켓 카테고리: 봇에게 " + name + "의 " + DashboardService.names(missing) + " 권한이 없어요.");
        }
    }

    private static void checkLogChannel(Viewer viewer, TicketConfig current, TicketConfig wanted, List<String> problems) {
        Guild guild = viewer.guild();
        Long id = wanted.logChannelId();
        if (id == null) {
            return;
        }
        if (isHidden(viewer, current, id)) {
            problems.add("기록 채널: " + DashboardAccess.HIDDEN_CHANNEL);
            return;
        }
        TextChannel channel = guild.getTextChannelById(id);
        if (channel == null) {
            if (wanted.enabled() || guild.getGuildChannelById(id) != null) {
                problems.add("기록 채널을 찾을 수 없어요. 텍스트 채널로 다시 골라 주세요.");
            }
            return;
        }
        List<Permission> missing = DashboardService.missingPermissions(guild, channel, LOG_CHANNEL_PERMISSIONS);
        if (wanted.enabled() && !missing.isEmpty()) {
            problems.add("기록 채널: 봇에게 " + viewer.nameOf(channel) + "의 " + DashboardService.names(missing) + " 권한이 없어요.");
        }
    }

    /** 저장돼 있지 않던 채널을 새로 골랐는데 이 사용자가 볼 수 없는지 */
    private static boolean isHidden(Viewer viewer, TicketConfig current, Long channelId) {
        return !channelId.equals(current.categoryId()) && !channelId.equals(current.logChannelId()) && !viewer.canPick(channelId);
    }

    // ------------------------------------------------------------------ 안내문 올리기

    JsonObject postPanel(long guildId, long userId, JsonObject body) throws ApiException {
        long deadline = deadline();
        Viewer viewer = access.viewer(guildId, userId);
        Guild guild = viewer.guild();
        Long channelId = LogConfigJson.readId(body.get("channelId"), "channelId");
        if (channelId == null) {
            throw ApiException.badRequest("channelId가 없어요.");
        }
        TicketConfig config = load(guildId);
        TextChannel channel = checkPanel(viewer, config, channelId);
        try {
            TicketConfig posted = within(deadline, () -> TicketPanels.post(channel, config));
            LOGGER.info("티켓 안내문 게시 (guild {}, channel {}, by {}, 대시보드)",
                    guild.getId(), channel.getId(), Long.toUnsignedString(userId));
            return toJson(viewer, posted, null);
        } catch (ExecutionException e) {
            LOGGER.warn("티켓 안내문 게시 실패 (guild {}, channel {})", guild.getId(), channel.getId(), e);
            throw new ApiException(502, "panel_failed", "안내문을 올리지 못했어요. 잠시 후 다시 시도해 주세요.");
        } catch (TimeoutException e) {
            LOGGER.warn("티켓 안내문 게시가 제때 끝나지 않음 (guild {}, channel {})", guild.getId(), channel.getId(), e);
            throw new ApiException(502, "panel_failed", "Discord의 응답이 늦어지고 있어요. 안내문이 올라갔는지 채널에서 확인해 주세요.");
        }
    }

    /** 저장된 설정으로 이 채널에 안내문을 올릴 수 있는지 확인합니다. */
    static TextChannel checkPanel(Viewer viewer, TicketConfig config, long channelId) throws ApiException {
        if (!config.enabled()) {
            throw invalid("안내문을 올릴 수 없어요.", "티켓이 꺼져 있어요. 티켓을 켜고 저장한 뒤 올려 주세요.");
        }
        if (config.buttons().isEmpty()) {
            throw invalid("안내문을 올릴 수 없어요.", "버튼이 없어요. 버튼을 하나 이상 만들고 저장한 뒤 올려 주세요.");
        }
        if (!viewer.canPick(channelId)) {
            throw invalid("안내문을 올릴 수 없어요.", DashboardAccess.HIDDEN_CHANNEL);
        }
        TextChannel channel = viewer.guild().getTextChannelById(channelId);
        if (channel == null) {
            throw invalid("안내문을 올릴 수 없어요.", "안내문은 텍스트 채널에만 올릴 수 있어요. 다시 골라 주세요.");
        }
        List<Permission> missing = DashboardService.missingPermissions(viewer.guild(), channel, PANEL_PERMISSIONS);
        if (!missing.isEmpty()) {
            throw invalid("안내문을 올릴 수 없어요.",
                    "봇에게 " + viewer.nameOf(channel) + "의 " + DashboardService.names(missing) + " 권한이 없어요.");
        }
        List<String> problems = new ArrayList<>();
        if (!viewer.can(channel, Permission.MESSAGE_SEND)) {
            problems.add("회원님에게 " + viewer.nameOf(channel) + "의 메시지 보내기 권한이 없어요.");
        }
        checkPanelAccess(viewer, config, problems);
        if (!problems.isEmpty()) {
            throw new ApiException(422, "invalid_settings", "안내문을 올릴 수 없어요.", problems);
        }
        return channel;
    }

    // ------------------------------------------------------------------ 역할 만들기

    /** 아무 권한도 없는 새 역할을 만듭니다. 티켓을 만들 수 있는 역할처럼 표시로만 쓰는 역할입니다. */
    JsonObject createRole(long guildId, long userId, JsonObject body) throws ApiException {
        long deadline = deadline();
        Viewer viewer = access.viewer(guildId, userId);
        Guild guild = viewer.guild();
        String name = readRoleName(body);
        if (!viewer.can(Permission.MANAGE_ROLES)) {
            throw invalid("역할을 만들 수 없어요.", "회원님에게 이 서버의 역할 관리하기 권한이 없어요.");
        }
        if (!guild.getSelfMember().hasPermission(Permission.MANAGE_ROLES)) {
            throw invalid("역할을 만들 수 없어요.",
                    "봇에게 이 서버의 " + DashboardService.names(List.of(Permission.MANAGE_ROLES)) + " 권한이 없어요.");
        }
        long roleDeadline = Math.min(deadline, System.nanoTime() + ROLE_TIMEOUT.toNanos());
        try {
            Role role = within(roleDeadline, () -> guild.createRole()
                    .setName(name).setPermissions(0L).setMentionable(false).setHoisted(false)
                    .reason("대시보드에서 만든 역할 (유저 " + Long.toUnsignedString(userId) + ")")
                    .timeout(ROLE_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)
                    .complete());
            LOGGER.info("역할 생성 (guild {}, role {}, by {}, 대시보드)", guild.getId(), role.getId(), Long.toUnsignedString(userId));
            return roleJson(role, mentionsAll(guild));
        } catch (ExecutionException e) {
            LOGGER.warn("역할 생성 실패 (guild {})", guild.getId(), e);
            throw new ApiException(502, "role_failed", "역할을 만들지 못했어요. 잠시 후 다시 시도해 주세요.");
        } catch (TimeoutException e) {
            LOGGER.warn("역할 생성이 제때 끝나지 않음 (guild {})", guild.getId(), e);
            throw new ApiException(502, "role_failed", "Discord의 응답이 늦어지고 있어요. 새로 고쳐서 역할이 만들어졌는지 확인해 주세요.");
        }
    }

    static String readRoleName(JsonObject body) throws ApiException {
        String name = TicketConfigJson.readText(body, "name");
        if (name.isEmpty() || name.length() > MAX_ROLE_NAME_LENGTH) {
            throw invalid("역할을 만들 수 없어요.", "역할 이름은 1~" + MAX_ROLE_NAME_LENGTH + "자로 입력해 주세요.");
        }
        if (name.contains("@everyone") || name.contains("@here")) {
            throw invalid("역할을 만들 수 없어요.", "역할 이름에 @everyone이나 @here는 쓸 수 없어요.");
        }
        return name;
    }

    // ------------------------------------------------------------------ helpers

    private static ApiException invalid(String message, String problem) {
        return new ApiException(422, "invalid_settings", message, List.of(problem));
    }

    private static long deadline() {
        return System.nanoTime() + REQUEST_BUDGET.toNanos();
    }

    /**
     * Discord 요청을 정해진 시각까지만 기다립니다.
     * JDA의 timeout은 요청을 보내기 전까지만 재므로, 보낸 뒤 응답이 늦는 것은 여기서 끊습니다. (요청 자체는 취소되지 않음)
     */
    static <T> T within(long deadline, Supplier<T> request) throws ExecutionException, TimeoutException {
        CompletableFuture<T> result = CompletableFuture.supplyAsync(request, Thread::startVirtualThread);
        try {
            return Objects.requireNonNull(result.get(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ExecutionException(e);
        }
    }
}
