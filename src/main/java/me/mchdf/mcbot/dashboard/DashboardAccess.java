package me.mchdf.mcbot.dashboard;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import me.mchdf.mcbot.database.query.DashboardGrants;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.ISnowflake;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.channel.concrete.Category;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.exceptions.ErrorResponseException;
import net.dv8tion.jda.api.requests.ErrorResponse;
import net.dv8tion.jda.api.utils.concurrent.Task;

/**
 * 누가 어느 서버의 대시보드를 쓸 수 있는지 판단하고, 소유자가 허락한 역할 · 유저를 관리합니다.
 * <ul>
 *   <li>소유자: 모든 설정 + 접근 권한 관리</li>
 *   <li>Discord의 "관리자" 권한이 있는 멤버: 모든 설정. 소유자가 따로 허락하지 않아도 됩니다.</li>
 *   <li>허락받은 역할을 가졌거나 직접 허락받은 유저: 자기 Discord 권한 안의 설정. 지금 그 서버에 있어야 합니다.</li>
 * </ul>
 */
final class DashboardAccess {

    private static final Logger LOGGER = LoggerFactory.getLogger(DashboardAccess.class);

    static final int MAX_ROLES = 20;
    static final int MAX_USERS = 50;
    private static final int SEARCH_LIMIT = 10;
    private static final int MAX_QUERY_LENGTH = 32;
    /** 웹 서버는 10초까지 기다리므로 그 안에 끝나야 합니다. */
    private static final Duration LOOKUP_TIMEOUT = Duration.ofSeconds(5);
    /** 화면 하나를 열 때도 여러 번 확인하므로, 멤버 조회 결과를 잠깐 다시 씁니다. 역할을 떼면 늦어도 이 시간 뒤에 막힙니다. */
    private static final Duration MEMBER_CACHE = Duration.ofSeconds(10);
    private static final int MAX_CACHED_MEMBERS = 1000;

    /** 새로 고른 채널이 없거나 볼 수 없을 때의 문구. 어느 쪽인지 알 수 없도록 하나로 씁니다. */
    static final String HIDDEN_CHANNEL = "볼 수 없는 채널은 고를 수 없어요. 새로 고친 뒤 다시 골라 주세요.";

    /**
     * 설정을 바꿀 수 있는 것이 확인된 접속자.
     *
     * @param member 서버의 소유자면 null
     */
    record Viewer(Guild guild, @Nullable Member member) {

        /** 서버 소유자이거나 "관리자" 권한이 있는지 */
        boolean isAdministrator() {
            return can(Permission.ADMINISTRATOR);
        }

        /** 이 사용자가 Discord의 서버 전체에서 이 권한을 갖고 있는지 */
        boolean can(Permission permission) {
            return member == null || member.hasPermission(permission);
        }

        /** 이 사용자가 Discord의 이 채널에서 이 권한을 갖고 있는지. 음성 채널은 "연결"도 있어야 합니다. */
        boolean can(GuildChannel channel, Permission permission) {
            return member == null || member.hasPermission(channel, permission);
        }

        /** 이 사용자가 Discord에서 볼 수 있는 채널인지. 카테고리는 안의 채널이 하나라도 보이면 보입니다. */
        boolean canSee(GuildChannel channel) {
            if (member == null || member.hasPermission(channel, Permission.VIEW_CHANNEL)) {
                return true;
            }
            // JDA는 음성 채널에 "연결" 권한이 없으면 볼 수도 없는 것으로 계산하지만, Discord에서는 목록에 보인다.
            // (멤버 수 채널은 보통 연결을 막아 둠) 소유자 · 관리자는 위에서 끝났으므로 부여된 권한만 보면 된다.
            if (channel.getType().isAudio() && member.getPermissionsExplicit(channel).contains(Permission.VIEW_CHANNEL)) {
                return true;
            }
            return channel instanceof Category category && category.getChannels().stream().anyMatch(this::canSee);
        }

        /** 새로 고를 수 있는 채널인지. 화면에 내려 주지 않는 스레드는 고를 수 없습니다. */
        boolean canPick(long channelId) {
            GuildChannel channel = guild.getGuildChannelById(channelId);
            return channel != null && !channel.getType().isThread() && canSee(channel);
        }

        /** 오류 문구에 쓸 채널 이름. 볼 수 없는 채널이면 이름을 감춥니다. */
        String nameOf(GuildChannel channel) {
            if (!canSee(channel)) {
                return "볼 수 없는 채널";
            }
            return (channel instanceof TextChannel ? "#" : "") + channel.getName() + " 채널";
        }
    }

    private record MemberKey(long guildId, long userId) {
    }

    private record CachedMember(CompletableFuture<Optional<Member>> member, long expiresAt) {
    }

    private final JDA jda;
    private final Map<MemberKey, CachedMember> members = new ConcurrentHashMap<>();

    DashboardAccess(JDA jda) {
        this.jda = jda;
    }

    // ------------------------------------------------------------------ 확인

    /** 봇이 들어가 있고 이 사용자가 설정을 바꿀 수 있는 길드 */
    Guild managed(long guildId, long userId) throws ApiException {
        return viewer(guildId, userId).guild();
    }

    /** {@link #managed}와 같은 확인을 하고, 볼 수 있는 채널을 가릴 수 있도록 멤버까지 돌려줍니다. */
    Viewer viewer(long guildId, long userId) throws ApiException {
        Guild guild = guild(guildId);
        if (isOwner(guild, userId)) {
            return new Viewer(guild, null);
        }
        Member member = await(member(guild, userId)).orElseThrow(DashboardAccess::noAccess);
        // 관리자는 허락한 목록과 상관없으므로, 목록을 읽지 못해도 들어올 수 있다.
        if (!isAdministrator(member) && !allows(grants(guild), member)) {
            throw noAccess();
        }
        return new Viewer(guild, member);
    }

    /** 이 사용자가 소유한 길드 */
    Guild owned(long guildId, long userId) throws ApiException {
        Guild guild = guild(guildId);
        if (!isOwner(guild, userId)) {
            throw new ApiException(403, "not_owner", "접근 권한은 서버 소유자만 관리할 수 있어요.");
        }
        return guild;
    }

    /**
     * 이 사용자가 설정을 바꿀 수 있는 모든 길드. 확인하지 못한 길드는 뺍니다.
     *
     * @param administratorOf 웹 서버가 Discord에서 본, 이 사용자가 관리자인 길드. 봇은 멤버를 메모리에 두지 않아
     *                        모든 길드를 물어보는 대신 이 길드만 확인합니다. 그대로 믿지 않고 권한을 직접 봅니다.
     */
    List<Viewer> managedGuilds(long userId, Set<Long> administratorOf) {
        return managedGuilds(userId, administratorOf, DashboardGrants.loadAll());
    }

    List<Viewer> managedGuilds(long userId, Set<Long> administratorOf, Map<Long, AccessGrants> grants) {
        Map<Guild, CompletableFuture<Optional<Member>>> lookups = new HashMap<>();
        for (Guild guild : jda.getGuilds()) {
            long guildId = guild.getIdLong();
            if (!isOwner(guild, userId) && (grants.containsKey(guildId) || administratorOf.contains(guildId))) {
                lookups.put(guild, member(guild, userId));
            }
        }
        try {
            CompletableFuture.allOf(lookups.values().toArray(CompletableFuture[]::new))
                    .get(LOOKUP_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException e) {
            LOGGER.warn("대시보드 접근 확인을 위한 멤버 조회 일부 실패 (user {})", Long.toUnsignedString(userId), e);
        }
        List<Viewer> viewers = new ArrayList<>();
        for (Guild guild : jda.getGuilds()) {
            if (isOwner(guild, userId)) {
                viewers.add(new Viewer(guild, null));
            } else if (lookups.containsKey(guild)) {
                found(lookups.get(guild))
                        .filter(member -> isAdministrator(member)
                                || allows(grants.getOrDefault(guild.getIdLong(), AccessGrants.NONE), member))
                        .ifPresent(member -> viewers.add(new Viewer(guild, member)));
            }
        }
        return viewers;
    }

    static boolean isOwner(Guild guild, long userId) {
        return guild.getOwnerIdLong() == userId;
    }

    private static boolean isAdministrator(Member member) {
        return member.hasPermission(Permission.ADMINISTRATOR);
    }

    /** 조회가 끝난 멤버. 아직이거나 실패했으면 비어 있습니다. */
    private static Optional<Member> found(CompletableFuture<Optional<Member>> lookup) {
        return lookup.isDone() && !lookup.isCompletedExceptionally() ? lookup.join() : Optional.empty();
    }

    private static boolean allows(AccessGrants grants, Member member) {
        return grants.allows(member.getIdLong(), member.getRoles().stream().map(ISnowflake::getIdLong).toList());
    }

    private static ApiException noAccess() {
        return new ApiException(403, "no_access", "이 서버의 설정을 볼 권한이 없어요.");
    }

    // ------------------------------------------------------------------ 접근 권한 관리 (소유자)

    JsonObject access(long guildId, long userId) throws ApiException {
        Guild guild = owned(guildId, userId);
        AccessGrants grants = grants(guild);
        return toJson(guild, grants, membersByIds(guild, grants.userIds()));
    }

    JsonObject update(long guildId, long userId, JsonObject body) throws ApiException {
        Guild guild = owned(guildId, userId);
        AccessGrants before = grants(guild);
        AccessGrants after = new AccessGrants(
                readIds(body, "roleIds", MAX_ROLES, "역할"), readIds(body, "userIds", MAX_USERS, "유저"));

        // 저장한 뒤의 조회가 실패해 "저장 실패"로 보이지 않도록, 필요한 조회는 저장 전에 끝낸다.
        Map<Long, Member> found = membersByIds(guild, after.userIds());
        List<String> problems = new ArrayList<>();
        for (long roleId : after.roleIds()) {
            Role role = guild.getRoleById(roleId);
            if (role == null) {
                problems.add("찾을 수 없는 역할이 있어요. 새로 고친 뒤 다시 골라 주세요.");
            } else if (!isSelectable(role)) {
                problems.add(role.getName() + " 역할에는 권한을 줄 수 없어요.");
            }
        }
        for (long id : after.userIds()) {
            Member member = found.get(id);
            if (id == guild.getOwnerIdLong()) {
                problems.add("서버 소유자는 이미 모든 설정을 바꿀 수 있어요.");
            } else if (member == null && !before.userIds().contains(id)) {
                // 이미 허락한 유저가 서버를 나간 것은 저장을 막지 않는다.
                problems.add("서버에 없는 유저가 있어요. 새로 고친 뒤 다시 골라 주세요.");
            } else if (member != null && member.getUser().isBot()) {
                problems.add(member.getEffectiveName() + "은(는) 봇이라서 고를 수 없어요.");
            }
        }
        if (!problems.isEmpty()) {
            throw ApiException.invalid(problems.stream().distinct().toList());
        }
        JsonObject result = toJson(guild, after, found);
        if (!DashboardGrants.save(guildId, before, after, userId)) {
            throw ApiException.saveFailed();
        }
        LOGGER.info("대시보드 접근 권한 저장 (guild {}, by {}) - 역할 {}, 유저 {}",
                guild.getId(), Long.toUnsignedString(userId), after.roleIds(), after.userIds());
        return result;
    }

    /** 이름의 앞부분이나 유저 ID로 멤버를 찾습니다. 봇과 소유자는 빼고 돌려줍니다. */
    JsonArray searchMembers(long guildId, long userId, @Nullable String query) throws ApiException {
        Guild guild = owned(guildId, userId);
        String text = query == null ? "" : query.strip();
        if (text.isEmpty() || text.length() > MAX_QUERY_LENGTH) {
            throw ApiException.badRequest("검색어는 1~" + MAX_QUERY_LENGTH + "자로 입력해 주세요.");
        }
        Map<Long, Member> found = new LinkedHashMap<>();
        if (isUserId(text)) {
            await(member(guild, Long.parseLong(text))).ifPresent(member -> found.put(member.getIdLong(), member));
        }
        if (found.isEmpty()) {
            // 봇과 소유자를 빼도 모자라지 않게 넉넉히 받는다.
            await(toFuture(guild.retrieveMembersByPrefix(text, SEARCH_LIMIT * 3)))
                    .forEach(member -> found.put(member.getIdLong(), member));
        }
        JsonArray result = new JsonArray();
        found.values().stream()
                .filter(member -> !member.getUser().isBot() && !member.isOwner())
                .limit(SEARCH_LIMIT)
                .forEach(member -> result.add(userJson(member.getUser(), member.getEffectiveName(), member.getEffectiveAvatarUrl(), true)));
        return result;
    }

    /** Discord ID로 볼 수 있는 숫자인지. long 범위를 넘는 19자리 숫자는 이름으로 찾습니다. */
    static boolean isUserId(String text) {
        return text.matches("[0-9]{17,18}|[1-8][0-9]{18}");
    }

    /** ID 목록을 읽습니다. 같은 ID는 하나로 칩니다. */
    static Set<Long> readIds(JsonObject body, String name, int max, String label) throws ApiException {
        JsonElement element = body.get(name);
        if (element == null || !element.isJsonArray()) {
            throw ApiException.badRequest(name + "는 배열이어야 해요.");
        }
        Set<Long> ids = new HashSet<>();
        for (JsonElement item : element.getAsJsonArray()) {
            Long id = LogConfigJson.readId(item, name);
            if (id == null) {
                throw ApiException.badRequest(name + "의 ID 형식이 잘못됐어요.");
            }
            ids.add(id);
        }
        if (ids.size() > max) {
            throw ApiException.invalid(List.of(label + "은(는) " + max + "개까지 고를 수 있어요."));
        }
        return ids;
    }

    /** 모두가 갖는 @everyone과, 봇 · 부스트처럼 Discord가 자동으로 붙이는 역할은 고를 수 없습니다. */
    static boolean isSelectable(Role role) {
        return !role.isPublicRole() && !role.isManaged();
    }

    // ------------------------------------------------------------------ JSON

    private JsonObject toJson(Guild guild, AccessGrants grants, Map<Long, Member> found) {
        JsonArray roles = new JsonArray();
        JsonArray roleIds = new JsonArray();
        for (Role role : guild.getRoles()) {
            if (!isSelectable(role)) {
                continue;
            }
            roles.add(roleJson(role));
            // 삭제된 역할은 화면에 보내지 않아, 다음에 저장할 때 정리된다.
            if (grants.roleIds().contains(role.getIdLong())) {
                roleIds.add(role.getId());
            }
        }

        JsonArray users = new JsonArray();
        List<JsonObject> items = new ArrayList<>();
        Map<Long, User> left = usersByIds(grants.userIds().stream().filter(id -> !found.containsKey(id)).toList());
        for (long id : grants.userIds()) {
            Member member = found.get(id);
            if (member != null) {
                items.add(userJson(member.getUser(), member.getEffectiveName(), member.getEffectiveAvatarUrl(), true));
            } else if (left.containsKey(id)) {
                User user = left.get(id);
                items.add(userJson(user, user.getEffectiveName(), user.getEffectiveAvatarUrl(), false));
            } else {
                JsonObject unknown = new JsonObject();
                unknown.addProperty("id", Long.toUnsignedString(id));
                unknown.addProperty("name", "알 수 없는 유저");
                unknown.addProperty("username", Long.toUnsignedString(id));
                unknown.addProperty("avatarUrl", (String) null);
                unknown.addProperty("inServer", false);
                items.add(unknown);
            }
        }
        items.stream().sorted(Comparator.comparing(item -> item.get("name").getAsString())).forEach(users::add);

        JsonObject json = new JsonObject();
        json.add("roles", roles);
        json.add("roleIds", roleIds);
        json.add("users", users);
        json.addProperty("maxRoles", MAX_ROLES);
        json.addProperty("maxUsers", MAX_USERS);
        return json;
    }

    static JsonObject roleJson(Role role) {
        JsonObject json = new JsonObject();
        json.addProperty("id", role.getId());
        json.addProperty("name", role.getName());
        int color = role.getColors().getPrimaryRaw();
        json.addProperty("color", color == Role.DEFAULT_COLOR_RAW ? null : String.format("#%06X", color & 0xFFFFFF));
        return json;
    }

    private static JsonObject userJson(User user, String name, String avatarUrl, boolean inServer) {
        JsonObject json = new JsonObject();
        json.addProperty("id", user.getId());
        json.addProperty("name", name);
        json.addProperty("username", user.getName());
        json.addProperty("avatarUrl", avatarUrl);
        json.addProperty("inServer", inServer);
        return json;
    }

    // ------------------------------------------------------------------ 조회

    private Guild guild(long guildId) throws ApiException {
        Guild guild = jda.getGuildById(guildId);
        if (guild == null) {
            throw new ApiException(404, "guild_not_found", "봇이 이 서버에 없어요.");
        }
        return guild;
    }

    private static AccessGrants grants(Guild guild) throws ApiException {
        AccessGrants grants = DashboardGrants.load(guild.getIdLong());
        if (grants == null) {
            throw new ApiException(503, "access_unavailable", "접근 권한을 확인하지 못했어요. 잠시 후 다시 시도해 주세요.");
        }
        return grants;
    }

    /** 이 서버의 멤버. 서버에 없으면 비어 있습니다. */
    private CompletableFuture<Optional<Member>> member(Guild guild, long userId) {
        long now = System.currentTimeMillis();
        MemberKey key = new MemberKey(guild.getIdLong(), userId);
        CachedMember cached = members.get(key);
        if (cached != null && cached.expiresAt() > now && !cached.member().isCompletedExceptionally()) {
            return cached.member();
        }
        if (members.size() >= MAX_CACHED_MEMBERS) {
            members.values().removeIf(entry -> entry.expiresAt() <= now);
            if (members.size() >= MAX_CACHED_MEMBERS) {
                members.clear();
            }
        }
        CompletableFuture<Optional<Member>> lookup = guild.retrieveMemberById(userId)
                .timeout(LOOKUP_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)
                .submit()
                .handle((member, error) -> {
                    if (error == null) {
                        return Optional.of(member);
                    }
                    if (isMissing(error)) {
                        return Optional.empty();
                    }
                    throw error instanceof CompletionException wrapped ? wrapped : new CompletionException(error);
                });
        members.put(key, new CachedMember(lookup, now + MEMBER_CACHE.toMillis()));
        return lookup;
    }

    private static boolean isMissing(Throwable error) {
        Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
        return cause instanceof ErrorResponseException response
                && (response.getErrorResponse() == ErrorResponse.UNKNOWN_MEMBER || response.getErrorResponse() == ErrorResponse.UNKNOWN_USER);
    }

    /** 서버에 있는 멤버만 돌려줍니다. */
    private static Map<Long, Member> membersByIds(Guild guild, Collection<Long> ids) throws ApiException {
        Map<Long, Member> result = new HashMap<>();
        if (!ids.isEmpty()) {
            await(toFuture(guild.retrieveMembersByIds(false, ids))).forEach(member -> result.put(member.getIdLong(), member));
        }
        return result;
    }

    /** 서버를 나간 유저의 이름. 조회하지 못한 유저는 빠집니다. */
    private Map<Long, User> usersByIds(Collection<Long> ids) {
        Map<Long, User> result = new ConcurrentHashMap<>();
        CompletableFuture<?>[] lookups = ids.stream()
                .map(id -> jda.retrieveUserById(id).submit().handle((user, error) -> user == null ? null : result.put(id, user)))
                .toArray(CompletableFuture[]::new);
        try {
            CompletableFuture.allOf(lookups).get(3, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException e) {
            LOGGER.debug("서버를 나간 유저 조회 일부 실패", e);
        }
        return new HashMap<>(result);
    }

    private static <T> CompletableFuture<T> toFuture(Task<T> task) {
        CompletableFuture<T> future = new CompletableFuture<>();
        task.setTimeout(LOOKUP_TIMEOUT).onSuccess(future::complete).onError(future::completeExceptionally);
        return future;
    }

    private static <T> T await(CompletableFuture<T> future) throws ApiException {
        try {
            return future.get(LOOKUP_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException e) {
            LOGGER.warn("대시보드 멤버 조회 실패", e);
        }
        throw new ApiException(503, "member_lookup_failed", "Discord에서 멤버 정보를 확인하지 못했어요. 잠시 후 다시 시도해 주세요.");
    }
}
