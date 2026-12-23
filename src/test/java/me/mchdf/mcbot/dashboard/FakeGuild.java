package me.mchdf.mcbot.dashboard;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import me.mchdf.mcbot.dashboard.DashboardAccess.Viewer;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.RoleColors;
import net.dv8tion.jda.api.entities.SelfMember;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.concrete.Category;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;

/** Discord 없이 채널 · 역할 · 권한을 흉내 내는 서버. 채널은 숨기지 않으면 모두에게 보입니다. */
final class FakeGuild {

    private final Map<Long, GuildChannel> channels = new LinkedHashMap<>();
    private final Map<Long, Role> roles = new LinkedHashMap<>();
    /** 접속한 멤버가 볼 수 없는 채널 */
    private final Set<Long> hidden = new HashSet<>();
    /** 봇에게 없는 권한. 서버 전체는 0 */
    private final Map<Long, Set<Permission>> botMissing = new HashMap<>();

    final SelfMember self = stub(SelfMember.class, (method, args) -> switch (method) {
        case "hasPermission" -> args.length == 2
                ? allowed(((GuildChannel) args[0]).getIdLong(), (Permission[]) args[1])
                : allowed(0, (Permission[]) args[0]);
        default -> throw new UnsupportedOperationException(method);
    });

    final Guild guild = stub(Guild.class, (method, args) -> switch (method) {
        case "getId" -> "1";
        case "getRoles" -> new ArrayList<>(roles.values());
        case "getRoleById" -> roles.get((Long) args[0]);
        case "getChannels" -> new ArrayList<>(channels.values());
        case "getGuildChannelById" -> channels.get((Long) args[0]);
        case "getTextChannelById" -> channels.get((Long) args[0]) instanceof TextChannel channel ? channel : null;
        case "getCategoryById" -> channels.get((Long) args[0]) instanceof Category category ? category : null;
        case "getSelfMember" -> self;
        default -> throw new UnsupportedOperationException(method);
    });

    /** 접속한 멤버에게 있는 권한. 서버 전체는 0. 채널은 보기만 할 수 있는 것이 기본 */
    private final Map<Long, Set<Permission>> granted = new HashMap<>();

    /** 소유자가 아닌 접속자. JDA처럼 음성 채널은 "연결"이 없으면 볼 수도 없다고 답합니다. */
    final Member member = stub(Member.class, (method, args) -> switch (method) {
        case "hasPermission" -> {
            Set<Permission> server = granted.getOrDefault(0L, Set.of());
            if (server.contains(Permission.ADMINISTRATOR)) {
                yield true;
            }
            if (args.length == 1) {
                yield server.containsAll(Arrays.asList((Permission[]) args[0]));
            }
            GuildChannel channel = (GuildChannel) args[0];
            Set<Permission> here = granted.getOrDefault(channel.getIdLong(), Set.of());
            yield !hidden.contains(channel.getIdLong())
                    && (!channel.getType().isAudio() || here.contains(Permission.VOICE_CONNECT))
                    && Arrays.stream((Permission[]) args[1])
                    .allMatch(permission -> permission == Permission.VIEW_CHANNEL || here.contains(permission));
        }
        case "getPermissionsExplicit" -> hidden.contains(((GuildChannel) args[0]).getIdLong())
                ? EnumSet.noneOf(Permission.class) : EnumSet.of(Permission.VIEW_CHANNEL);
        default -> throw new UnsupportedOperationException(method);
    });

    private boolean allowed(long channelId, Permission[] permissions) {
        return botMissing.getOrDefault(channelId, Set.of()).stream().noneMatch(Arrays.asList(permissions)::contains);
    }

    Viewer owner() {
        return new Viewer(guild, null);
    }

    Viewer viewer() {
        return new Viewer(guild, member);
    }

    FakeGuild role(long id, String name) {
        return role(id, name, false, false);
    }

    FakeGuild role(long id, String name, boolean managed, boolean mentionable) {
        roles.put(id, stub(Role.class, (method, args) -> switch (method) {
            case "getIdLong" -> id;
            case "getId" -> Long.toUnsignedString(id);
            case "getName" -> name;
            case "isManaged" -> managed;
            case "isPublicRole" -> name.equals("@everyone");
            case "isMentionable" -> mentionable;
            case "getColors" -> new RoleColors(id == 10 ? 0x00FF00 : Role.DEFAULT_COLOR_RAW, Role.DEFAULT_COLOR_RAW, Role.DEFAULT_COLOR_RAW);
            default -> throw new UnsupportedOperationException(method);
        }));
        return this;
    }

    FakeGuild text(long id, String name, long parentId) {
        return channel(TextChannel.class, ChannelType.TEXT, id, name, parentId);
    }

    FakeGuild voice(long id, String name) {
        return channel(VoiceChannel.class, ChannelType.VOICE, id, name, 0);
    }

    FakeGuild category(long id, String name) {
        return channel(Category.class, ChannelType.CATEGORY, id, name, 0);
    }

    FakeGuild thread(long id, String name) {
        return channel(ThreadChannel.class, ChannelType.GUILD_PUBLIC_THREAD, id, name, 0);
    }

    FakeGuild hide(long... ids) {
        Arrays.stream(ids).forEach(hidden::add);
        return this;
    }

    FakeGuild botLacks(long channelId, Permission... permissions) {
        botMissing.put(channelId, Set.of(permissions));
        return this;
    }

    /** 접속한 멤버에게 권한을 줍니다. 서버 전체는 0 */
    FakeGuild grant(long channelId, Permission... permissions) {
        granted.put(channelId, Set.of(permissions));
        return this;
    }

    private FakeGuild channel(Class<? extends GuildChannel> kind, ChannelType type, long id, String name, long parentId) {
        channels.put(id, stub(kind, (method, args) -> switch (method) {
            case "getIdLong" -> id;
            case "getId" -> Long.toUnsignedString(id);
            case "getName" -> name;
            case "getType" -> type;
            case "getParentCategoryIdLong" -> parentId;
            case "getParentCategoryId" -> Long.toUnsignedString(parentId);
            // 카테고리에 속한 채널. 이 테스트에서는 이름이 "카테고리 이름/..."인 채널
            case "getChannels" -> channels.values().stream().filter(channel -> channel.getName().startsWith(name + "/")).toList();
            default -> throw new UnsupportedOperationException(method);
        }));
        return this;
    }

    interface Handler {
        Object call(String method, Object[] args);
    }

    static <T> T stub(Class<T> type, Handler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, args) -> handler.call(method.getName(), args)));
    }

    static List<String> names(Iterable<? extends com.google.gson.JsonElement> items) {
        List<String> names = new ArrayList<>();
        items.forEach(item -> names.add(Objects.requireNonNull(item).getAsJsonObject().get("name").getAsString()));
        return names;
    }
}
