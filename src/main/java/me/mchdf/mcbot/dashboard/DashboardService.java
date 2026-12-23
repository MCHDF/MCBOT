package me.mchdf.mcbot.dashboard;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import me.mchdf.mcbot.commands.About;
import me.mchdf.mcbot.dashboard.DashboardAccess.Viewer;
import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.database.query.LogConfigs;
import me.mchdf.mcbot.database.query.MCGuild;
import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import me.mchdf.mcbot.log.LogCategory;
import me.mchdf.mcbot.log.LogConfig;
import me.mchdf.mcbot.log.LogConfig.CategorySettings;
import me.mchdf.mcbot.log.LogEvent;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.attribute.ICategorizableChannel;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;

/**
 * 대시보드 요청을 봇의 메모리 설정과 DB에 반영합니다.
 * <p>
 * 슬래시 명령어(/log setup, /countch-manager, /info-manager)와 같은 저장 경로를 쓰므로,
 * 웹에서 바꾼 설정은 재시작 없이 바로 적용되고 30초 주기 저장에 덮어써지지 않습니다.
 */
public final class DashboardService implements DashboardBackend {

    private static final Logger LOGGER = LoggerFactory.getLogger(DashboardService.class);

    /** DB 컬럼 길이를 넘으면 INSERT와 주기 저장이 실패하므로 /countch-manager와 같은 상한을 씀 */
    static final int MAX_COUNT_TITLE_LENGTH = GuildData.MAX_COUNT_CHANNEL_TITLE_LENGTH;

    private static final Map<Permission, String> PERMISSION_NAMES = Map.ofEntries(
            Map.entry(Permission.VIEW_CHANNEL, "채널 보기"),
            Map.entry(Permission.MESSAGE_SEND, "메시지 보내기"),
            Map.entry(Permission.MESSAGE_EMBED_LINKS, "링크 첨부"),
            Map.entry(Permission.MESSAGE_ATTACH_FILES, "파일 첨부"),
            Map.entry(Permission.MESSAGE_HISTORY, "메시지 기록 보기"),
            Map.entry(Permission.MESSAGE_SEND_IN_THREADS, "스레드에서 메시지 보내기"),
            Map.entry(Permission.CREATE_PUBLIC_THREADS, "공개 스레드 만들기"),
            Map.entry(Permission.MANAGE_THREADS, "스레드 관리하기"),
            Map.entry(Permission.MANAGE_CHANNEL, "채널 관리하기"),
            Map.entry(Permission.MANAGE_PERMISSIONS, "권한 관리하기"),
            Map.entry(Permission.MANAGE_ROLES, "역할 관리하기"),
            Map.entry(Permission.VOICE_CONNECT, "연결")
    );
    /** 멤버 카운트 채널의 이름을 바꾸려면 필요한 권한 */
    private static final List<Permission> COUNT_CHANNEL_PERMISSIONS =
            List.of(Permission.VIEW_CHANNEL, Permission.VOICE_CONNECT, Permission.MANAGE_CHANNEL);

    private final JDA jda;
    private final UserCardService cards;
    private final DashboardAccess access;
    private final TicketSettingsService tickets;

    public DashboardService(JDA jda) {
        this.jda = jda;
        this.cards = new UserCardService(jda);
        this.access = new DashboardAccess(jda);
        this.tickets = new TicketSettingsService(jda, access);
    }

    // ------------------------------------------------------------------ 조회

    @Override
    public JsonObject meta() {
        JsonObject json = new JsonObject();
        json.addProperty("name", jda.getSelfUser().getName());
        json.addProperty("avatarUrl", jda.getSelfUser().getEffectiveAvatarUrl());
        json.addProperty("inviteUrl", About.inviteUrl(jda));
        json.addProperty("guildCount", jda.getGuilds().size());
        return json;
    }

    @Override
    public JsonArray managedGuilds(long userId, Set<Long> administratorOf) {
        JsonArray guilds = new JsonArray();
        for (Viewer viewer : access.managedGuilds(userId, administratorOf)) {
            Guild guild = viewer.guild();
            if (GuildDataManager.getData().fromGuild(guild) == null) {
                continue;
            }
            JsonObject item = new JsonObject();
            item.addProperty("id", guild.getId());
            item.addProperty("name", guild.getName());
            item.addProperty("iconUrl", guild.getIconUrl());
            item.addProperty("memberCount", guild.getMemberCount());
            item.addProperty("owner", DashboardAccess.isOwner(guild, userId));
            item.addProperty("administrator", viewer.isAdministrator());
            guilds.add(item);
        }
        return guilds;
    }

    @Override
    public JsonObject guild(long guildId, long userId) throws ApiException {
        Viewer viewer = access.viewer(guildId, userId);
        Guild guild = viewer.guild();
        GuildData data = data(guild);

        JsonObject json = new JsonObject();
        // 이 봇이 지원하는 기능. 먼저 배포된 웹이 예전 봇에 없는 화면을 보여 주지 않도록 함
        JsonArray features = new JsonArray();
        features.add("ticket");
        features.add("ticket-button-toggle");
        json.add("features", features);
        json.add("guild", overview(guild));
        json.add("channels", channels(viewer));
        json.add("settings", settings(guild, data));
        json.add("logCategories", logCategories());
        JsonObject viewerJson = new JsonObject();
        viewerJson.addProperty("owner", DashboardAccess.isOwner(guild, userId));
        // 로그 설정과, 비공개 티켓을 볼 사람을 바꿀 수 있는지
        viewerJson.addProperty("administrator", viewer.isAdministrator());
        json.add("viewer", viewerJson);
        return json;
    }

    private JsonObject overview(Guild guild) {
        JsonObject json = new JsonObject();
        json.addProperty("id", guild.getId());
        json.addProperty("name", guild.getName());
        json.addProperty("iconUrl", guild.getIconUrl());
        json.addProperty("memberCount", guild.getMemberCount());
        json.addProperty("onlineCount", onlineCount(guild));
        int text = 0;
        int voice = 0;
        for (GuildChannel channel : guild.getChannels()) {
            switch (channel.getType()) {
                case TEXT, NEWS, FORUM, MEDIA -> text++;
                case VOICE, STAGE -> voice++;
                default -> { }
            }
        }
        json.addProperty("textChannelCount", text);
        json.addProperty("voiceChannelCount", voice);
        json.addProperty("roleCount", Math.max(0, guild.getRoles().size() - 1)); // @everyone 제외
        json.addProperty("boostCount", guild.getBoostCount());
        json.addProperty("boostTier", Math.max(0, guild.getBoostTier().getKey()));
        json.addProperty("createdAt", guild.getTimeCreated().toInstant().toString());
        json.addProperty("botJoinedAt", guild.getSelfMember().getTimeJoined().toInstant().toString());
        return json;
    }

    /** 대략적인 접속 인원. Discord에 물어봐야 해서 오래 걸리거나 실패하면 null */
    private static @Nullable Integer onlineCount(Guild guild) {
        try {
            return guild.retrieveMetaData().submit().get(3, TimeUnit.SECONDS).getApproximatePresences();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (Exception e) {
            LOGGER.debug("접속 인원 조회 실패 (guild {})", guild.getId(), e);
            return null;
        }
    }

    /** 접속한 사용자가 Discord에서 볼 수 있는 채널만 */
    static JsonArray channels(Viewer viewer) {
        Guild guild = viewer.guild();
        JsonArray channels = new JsonArray();
        for (GuildChannel channel : guild.getChannels()) {
            if (!viewer.canSee(channel)) {
                continue;
            }
            JsonObject item = new JsonObject();
            item.addProperty("id", channel.getId());
            item.addProperty("name", channel.getName());
            item.addProperty("type", channel.getType().name());
            String parentId = null;
            if (channel instanceof ICategorizableChannel categorizable && categorizable.getParentCategoryIdLong() != 0) {
                parentId = categorizable.getParentCategoryId();
            }
            item.addProperty("parentId", parentId);
            // 봇에게 없는 권한. 화면에서 고르기 전에 알려 주는 용도이고, 저장할 때 다시 확인함
            List<Permission> needed = switch (channel.getType()) {
                case TEXT -> List.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND,
                        Permission.MESSAGE_EMBED_LINKS, Permission.MESSAGE_ATTACH_FILES);
                case VOICE -> COUNT_CHANNEL_PERMISSIONS;
                default -> List.of();
            };
            JsonArray missing = new JsonArray();
            missingPermissions(guild, channel, needed).forEach(permission -> missing.add(permission.name()));
            item.add("missingPermissions", missing);
            channels.add(item);
        }
        return channels;
    }

    private static JsonObject settings(Guild guild, GuildData data) {
        JsonObject json = new JsonObject();
        json.add("log", LogConfigJson.toJson(data.getLogConfig()));
        json.add("countChannel", countChannelJson(guild, data));
        json.addProperty("infoOthers", data.isInfoOthersAllowed());
        return json;
    }

    private static JsonObject countChannelJson(Guild guild, GuildData data) {
        JsonObject json = new JsonObject();
        json.addProperty("channelId", data.getCountChannelID());
        // 꺼져 있으면 끄기 전에 쓰던 제목을 내려 줘서, 다시 켤 때 화면이 그 제목을 채워 보내게 함
        json.addProperty("title", data.getCountChannelTitleOrLast());
        json.addProperty("defaultTitle", GuildData.DEFAULT_COUNT_CHANNEL_TITLE);
        json.addProperty("memberCount", guild.getMemberCount());
        return json;
    }

    /** 카테고리 · 이벤트 정의. 화면이 봇의 정의를 그대로 따라가도록 함께 내려 줌 */
    static JsonArray logCategories() {
        JsonArray categories = new JsonArray();
        for (LogCategory category : LogCategory.values()) {
            JsonObject item = new JsonObject();
            item.addProperty("key", category.key);
            item.addProperty("label", category.label);
            item.addProperty("color", String.format("#%06X", category.color.getRGB() & 0xFFFFFF));
            item.addProperty("botsToggleable", category.botsToggleable);
            item.addProperty("botsTitle", category.botsTitle);
            item.addProperty("botsHint", category.botsHint);
            JsonArray exclusionTypes = new JsonArray();
            category.exclusionChannelTypes().forEach(type -> exclusionTypes.add(type.name()));
            item.add("exclusionChannelTypes", exclusionTypes);
            JsonArray permissions = new JsonArray();
            category.requiredPermissions().forEach(permission -> {
                JsonObject p = new JsonObject();
                p.addProperty("key", permission.name());
                p.addProperty("label", permissionName(permission));
                permissions.add(p);
            });
            item.add("requiredPermissions", permissions);
            JsonArray events = new JsonArray();
            for (LogEvent event : category.events()) {
                JsonObject e = new JsonObject();
                e.addProperty("key", event.key);
                e.addProperty("label", event.label);
                e.addProperty("description", event.description);
                events.add(e);
            }
            item.add("events", events);
            categories.add(item);
        }
        return categories;
    }

    // ------------------------------------------------------------------ 로그 설정

    @Override
    public JsonObject updateLog(long guildId, long userId, JsonObject body) throws ApiException {
        Viewer viewer = access.viewer(guildId, userId);
        requireLogAccess(viewer);
        Guild guild = viewer.guild();
        GuildData data = data(guild);

        LogConfig before = data.getLogConfig();
        LogConfig config = LogConfigJson.fromJson(body, before);
        List<String> problems = validateLog(viewer, before, config);
        if (!problems.isEmpty()) {
            throw ApiException.invalid(problems);
        }
        if (!LogConfigs.save(guildId, config, userId)) {
            throw ApiException.saveFailed();
        }
        data.setLogConfig(config);
        LOGGER.info("로그 설정 저장 (guild {}, by {}, 대시보드) - {}", guild.getId(), Long.toUnsignedString(userId), config);
        return settings(guild, data);
    }

    /** 로그는 볼 수 없는 채널의 내용까지 옮겨 적고 감사 기록이 되기도 하므로, /log setup처럼 관리자만 바꿀 수 있습니다. */
    static void requireLogAccess(Viewer viewer) throws ApiException {
        if (!viewer.isAdministrator()) {
            throw ApiException.invalid(List.of("로그 설정은 서버 소유자나 관리자 권한이 있는 사람만 바꿀 수 있어요."));
        }
    }

    /** 저장 전 확인. /log setup 패널의 확인과 같은 기준에, 새로 고른 채널을 볼 수 있는지까지 확인 */
    static List<String> validateLog(Viewer viewer, LogConfig before, LogConfig config) {
        Guild guild = viewer.guild();
        Set<Long> hidden = channelIds(config);
        hidden.removeAll(channelIds(before));
        hidden.removeIf(viewer::canPick);

        List<String> problems = new ArrayList<>();
        if (config.defaultChannelId() != null && hidden.contains(config.defaultChannelId())) {
            problems.add("기본 로그 채널: " + DashboardAccess.HIDDEN_CHANNEL);
        } else if (config.defaultChannelId() != null && guild.getTextChannelById(config.defaultChannelId()) == null) {
            problems.add("기본 로그 채널을 찾을 수 없어요. 다시 골라 주세요.");
        }
        for (LogCategory category : LogCategory.values()) {
            CategorySettings settings = config.get(category);
            if (settings.channelId() != null && hidden.contains(settings.channelId())) {
                problems.add(category.label + ": " + DashboardAccess.HIDDEN_CHANNEL);
                continue;
            }
            if (settings.channelId() != null && guild.getTextChannelById(settings.channelId()) == null) {
                problems.add(category.label + ": 로그 채널을 찾을 수 없어요. 다시 골라 주세요.");
                continue;
            }
            for (long excludedId : settings.excludedChannels()) {
                if (hidden.contains(excludedId)) {
                    problems.add(category.label + ": 제외 채널 중 " + DashboardAccess.HIDDEN_CHANNEL);
                    break;
                }
                GuildChannel excluded = guild.getGuildChannelById(excludedId);
                if (excluded == null || !category.exclusionChannelTypes().contains(excluded.getType())) {
                    problems.add(category.label + ": 제외 채널 중 고를 수 없는 채널이 있어요.");
                    break;
                }
            }
            if (!settings.enabled()) {
                continue;
            }
            if (settings.events().isEmpty()) {
                problems.add(category.label + ": 기록할 이벤트를 하나 이상 골라 주세요.");
            }
            Long channelId = config.channelIdFor(category);
            if (channelId == null) {
                problems.add(category.label + ": 기록할 채널이 없어요. 기본 로그 채널을 고르거나 이 카테고리의 채널을 지정해 주세요.");
                continue;
            }
            TextChannel channel = guild.getTextChannelById(channelId);
            if (channel == null || hidden.contains(channelId)) {
                continue; // 위에서 이미 알림
            }
            List<Permission> missing = missingPermissions(guild, channel, category.requiredPermissions());
            if (!missing.isEmpty()) {
                problems.add(category.label + ": 봇에게 " + viewer.nameOf(channel) + "의 " + names(missing) + " 권한이 없어요.");
            }
        }
        return problems;
    }

    /** 설정에 들어 있는 모든 채널 */
    private static Set<Long> channelIds(LogConfig config) {
        Set<Long> ids = new HashSet<>();
        if (config.defaultChannelId() != null) {
            ids.add(config.defaultChannelId());
        }
        for (LogCategory category : LogCategory.values()) {
            CategorySettings settings = config.get(category);
            if (settings.channelId() != null) {
                ids.add(settings.channelId());
            }
            ids.addAll(settings.excludedChannels());
        }
        return ids;
    }

    // ------------------------------------------------------------------ 멤버 카운트 채널

    @Override
    public JsonObject updateCountChannel(long guildId, long userId, JsonObject body) throws ApiException {
        Viewer viewer = access.viewer(guildId, userId);
        Guild guild = viewer.guild();
        GuildData data = data(guild);

        if (!body.has("channelId")) {
            throw ApiException.badRequest("channelId가 없어요.");
        }
        Long channelId = LogConfigJson.readId(body.get("channelId"), "channelId");

        checkCountChannelAccess(viewer, data.getCountChannelID(), channelId);

        if (channelId == null) {
            if (data.hasCountChannel()) {
                // 채널 설정(행)은 지우지만 제목은 기억해 둠. 저장에 실패해도 끄는 것은 그대로 진행
                String title = data.getCountChannelTitleOrLast();
                data.setLastCountChannelTitle(title);
                MCGuild.saveLastCountChannelTitle(data.getID(), title);
                data.removeCountChannel();
                data.setMemberCountActivate(false);
                LOGGER.info("카운트 채널 해제 (guild {}, by {}, 대시보드)", guild.getId(), Long.toUnsignedString(userId));
            }
            return settings(guild, data);
        }

        String title = readTitle(body.get("title"));
        VoiceChannel channel = guild.getVoiceChannelById(channelId);
        if (channel == null) {
            throw ApiException.invalid(List.of("음성 채널을 찾을 수 없어요. 다시 골라 주세요."));
        }
        List<Permission> missing = missingPermissions(guild, channel, COUNT_CHANNEL_PERMISSIONS);
        if (!missing.isEmpty()) {
            throw ApiException.invalid(List.of(
                    "봇에게 " + viewer.nameOf(channel) + "의 " + names(missing) + " 권한이 없어서 채널 이름을 바꿀 수 없어요."));
        }

        if (!data.hasCountChannel()) {
            // 주기 저장은 UPDATE만 하므로 행을 먼저 만들어 둠 (/countch-manager와 같은 방식)
            try (
                    Connection connection = SQLDataSource.getConnection();
                    PreparedStatement create = connection.prepareStatement("INSERT INTO guild_count_member VALUES (?,?,?,?);")
            ) {
                create.setString(1, data.getID());
                create.setString(2, channel.getId());
                create.setString(3, title);
                create.setBoolean(4, true);
                create.executeUpdate();
            } catch (SQLException e) {
                LOGGER.error("카운트 채널 저장 실패 (guild {})", data.getID(), e);
                throw ApiException.saveFailed();
            }
        }
        data.setCountChannel(channel);
        data.setCountChannelTitle(title);
        data.setMemberCountActivate(true);
        data.updateCountChannelName(guild.getMemberCount());
        LOGGER.info("카운트 채널 저장 (guild {}, channel {}, by {}, 대시보드)", guild.getId(), channel.getId(), Long.toUnsignedString(userId));
        return settings(guild, data);
    }

    /**
     * 봇이 대신 채널 이름을 바꾸므로, 이 사용자도 Discord에서 그 채널을 관리할 수 있어야 합니다.
     * 끄거나 다른 채널로 옮길 때는 지금 쓰는 채널도 확인합니다. 지워진 채널은 확인하지 않습니다.
     */
    static void checkCountChannelAccess(Viewer viewer, @Nullable String currentId, @Nullable Long wantedId) throws ApiException {
        if (wantedId != null && !Long.toUnsignedString(wantedId).equals(currentId) && !viewer.canPick(wantedId)) {
            throw ApiException.invalid(List.of(DashboardAccess.HIDDEN_CHANNEL));
        }
        List<String> problems = new ArrayList<>();
        for (Long id : Arrays.asList(currentId == null ? null : (Long) Long.parseUnsignedLong(currentId), wantedId)) {
            GuildChannel channel = id == null ? null : viewer.guild().getGuildChannelById(id);
            if (channel != null && !viewer.can(channel, Permission.MANAGE_CHANNEL)) {
                problems.add("회원님에게 " + viewer.nameOf(channel) + "의 " + names(List.of(Permission.VOICE_CONNECT, Permission.MANAGE_CHANNEL))
                        + " 권한이 모두 있어야 바꿀 수 있어요.");
            }
        }
        if (!problems.isEmpty()) {
            throw ApiException.invalid(problems.stream().distinct().toList());
        }
    }

    /** 채널 제목을 읽습니다. 비어 있으면 기본 제목 */
    static String readTitle(@Nullable JsonElement element) throws ApiException {
        if (element == null || element.isJsonNull()) {
            return GuildData.DEFAULT_COUNT_CHANNEL_TITLE;
        }
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
            throw ApiException.badRequest("title은 문자열이어야 해요.");
        }
        String title = element.getAsString().strip();
        if (title.isEmpty()) {
            return GuildData.DEFAULT_COUNT_CHANNEL_TITLE;
        }
        if (title.length() > MAX_COUNT_TITLE_LENGTH) {
            throw ApiException.invalid(List.of("채널 제목은 " + MAX_COUNT_TITLE_LENGTH + "자까지 쓸 수 있어요."));
        }
        return title;
    }

    // ------------------------------------------------------------------ /info 타인 조회

    @Override
    public JsonObject updateInfoOthers(long guildId, long userId, JsonObject body) throws ApiException {
        Guild guild = access.managed(guildId, userId);
        GuildData data = data(guild);

        JsonElement allowed = body.get("allowed");
        if (allowed == null || !allowed.isJsonPrimitive() || !allowed.getAsJsonPrimitive().isBoolean()) {
            throw ApiException.badRequest("allowed는 true 또는 false여야 해요.");
        }
        if (!MCGuild.saveInfoOthersAllowed(data.getID(), allowed.getAsBoolean())) {
            throw ApiException.saveFailed();
        }
        data.setInfoOthersAllowed(allowed.getAsBoolean());
        LOGGER.info("/info 타인 조회 저장 (guild {}, {}, by {}, 대시보드)", guild.getId(), allowed.getAsBoolean(), Long.toUnsignedString(userId));
        return settings(guild, data);
    }

    // ------------------------------------------------------------------ 티켓

    @Override
    public JsonObject ticket(long guildId, long userId) throws ApiException {
        return tickets.ticket(guildId, userId);
    }

    @Override
    public JsonObject updateTicket(long guildId, long userId, JsonObject body) throws ApiException {
        return tickets.update(guildId, userId, body);
    }

    @Override
    public JsonObject postTicketPanel(long guildId, long userId, JsonObject body) throws ApiException {
        return tickets.postPanel(guildId, userId, body);
    }

    @Override
    public JsonObject createRole(long guildId, long userId, JsonObject body) throws ApiException {
        return tickets.createRole(guildId, userId, body);
    }

    // ------------------------------------------------------------------ 접근 권한

    @Override
    public JsonObject access(long guildId, long userId) throws ApiException {
        return access.access(guildId, userId);
    }

    @Override
    public JsonObject updateAccess(long guildId, long userId, JsonObject body) throws ApiException {
        return access.update(guildId, userId, body);
    }

    @Override
    public JsonArray searchMembers(long guildId, long userId, @Nullable String query) throws ApiException {
        return access.searchMembers(guildId, userId, query);
    }

    // ------------------------------------------------------------------ XP 카드 (개인 설정)

    @Override
    public JsonObject card(long userId) throws ApiException {
        return cards.card(userId);
    }

    @Override
    public JsonObject updateCard(long userId, JsonObject body) throws ApiException {
        return cards.update(userId, body);
    }

    @Override
    public byte[] cardPreview(long userId, @Nullable String theme, @Nullable String accent, @Nullable String banner) throws ApiException {
        return cards.preview(userId, theme, accent, banner);
    }

    // ------------------------------------------------------------------ helpers

    private static GuildData data(Guild guild) throws ApiException {
        GuildData data = GuildDataManager.getData().fromGuild(guild);
        if (data == null) {
            throw new ApiException(503, "guild_not_ready", "서버 정보를 아직 불러오지 못했어요. 잠시 후 다시 시도해 주세요.");
        }
        return data;
    }

    static List<Permission> missingPermissions(Guild guild, GuildChannel channel, Iterable<Permission> needed) {
        List<Permission> missing = new ArrayList<>();
        for (Permission permission : needed) {
            if (!guild.getSelfMember().hasPermission(channel, permission)) {
                missing.add(permission);
            }
        }
        return missing;
    }

    private static String permissionName(Permission permission) {
        return Objects.requireNonNullElse(PERMISSION_NAMES.get(permission), permission.getName());
    }

    static String names(List<Permission> permissions) {
        return String.join(", ", permissions.stream().map(DashboardService::permissionName).toList());
    }
}
