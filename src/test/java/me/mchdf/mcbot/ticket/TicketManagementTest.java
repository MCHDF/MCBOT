package me.mchdf.mcbot.ticket;

import java.lang.reflect.Proxy;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.IMentionable;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.SelfMember;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.requests.restaction.ChannelAction;
import net.dv8tion.jda.api.utils.messages.MessageCreateData;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class TicketManagementTest {

    private static final long GUILD = 1;
    private static final long OPENER = 2;
    private static final long BOT = 3;
    private static final long STAFF = 20;
    private static final long DELETED = 21;
    private static final long MENTION = 30;
    private static final Set<Permission> PARTICIPANT = EnumSet.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND,
            Permission.MESSAGE_ATTACH_FILES, Permission.MESSAGE_HISTORY);

    private final Map<Long, Collection<?>> allowed = new HashMap<>();
    private final Map<Long, Collection<?>> denied = new HashMap<>();
    private final TextChannel created = stub(TextChannel.class, Map.of());

    @Test
    void onlyParticipantsAndTheBotSeeTheTicket() {
        create(EnumSet.allOf(Permission.class));

        assertEquals(Map.of(GUILD, Set.of(Permission.VIEW_CHANNEL)), denied);
        assertEquals(Set.of(OPENER, BOT, STAFF, MENTION), allowed.keySet());
        assertEquals(PARTICIPANT, allowed.get(OPENER));
        assertEquals(PARTICIPANT, allowed.get(STAFF));
        assertEquals(PARTICIPANT, allowed.get(MENTION));
        assertEquals(EnumSet.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND, Permission.MESSAGE_EMBED_LINKS,
                Permission.MESSAGE_ATTACH_FILES, Permission.MESSAGE_HISTORY, Permission.MANAGE_CHANNEL,
                Permission.MESSAGE_MENTION_EVERYONE), allowed.get(BOT));
    }

    @Test
    void permissionsTheBotLacksAreNotGranted() {
        Set<Permission> own = EnumSet.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND, Permission.MANAGE_CHANNEL);
        create(own);

        assertEquals(EnumSet.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND), allowed.get(OPENER));
        assertEquals(EnumSet.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND), allowed.get(STAFF));
        assertEquals(own, allowed.get(BOT));
    }

    @Test
    void openerAndRolesAreMentionedInTheFirstMessage() {
        IMentionable opener = stub(IMentionable.class, Map.of("getAsMention", "<@2>"));
        MessageCreateData alone = TicketManagement.notice(opener, List.of(), button());
        MessageCreateData withRole = TicketManagement.notice(opener, List.of(role(MENTION)), button());

        assertEquals("<@2>", alone.getContent());
        assertEquals("<@2> <@&30>", withRole.getContent());
        assertEquals(EnumSet.of(Message.MentionType.USER, Message.MentionType.ROLE), withRole.getAllowedMentions());
        assertEquals("티켓 제목", withRole.getEmbeds().getFirst().getTitle());
        assertEquals("티켓 안내", withRole.getEmbeds().getFirst().getDescription());
        assertEquals("btn:manage:ticket-close",
                withRole.getComponents().getFirst().asActionRow().getButtons().getFirst().getCustomId());
    }

    private void create(Set<Permission> own) {
        ChannelAction<?>[] action = new ChannelAction<?>[1];
        action[0] = (ChannelAction<?>) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{ChannelAction.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "addRolePermissionOverride", "addMemberPermissionOverride" -> {
                        if (args[1] != null) {
                            allowed.put((Long) args[0], (Collection<?>) args[1]);
                        }
                        if (args[2] != null) {
                            denied.put((Long) args[0], (Collection<?>) args[2]);
                        }
                        yield proxy;
                    }
                    case "timeout" -> proxy;
                    case "complete" -> created;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
        SelfMember self = stub(SelfMember.class, Map.of("getPermissions", own, "getIdLong", BOT));
        Role everyone = role(GUILD);
        Guild guild = (Guild) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{Guild.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getIdLong" -> GUILD;
                    case "getId" -> Long.toString(GUILD);
                    case "getSelfMember" -> self;
                    case "getPublicRole" -> everyone;
                    case "getRoleById" -> args[0].equals(DELETED) ? null : role((Long) args[0]);
                    case "createTextChannel" -> {
                        assertEquals("문의-byeol", args[0]);
                        yield action[0];
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                });
        Member opener = stub(Member.class, Map.of("getIdLong", OPENER,
                "getUser", stub(User.class, Map.of("getName", "byeol"))));
        // @everyone을 담당 역할로 골라도 모두에게 열리지 않아야 한다.
        TicketConfig config = new TicketConfig(true, "제목", "내용", List.of(button()), null, null,
                Set.of(), Set.of(GUILD, STAFF, DELETED), null);
        assertSame(created, TicketManagement.createChannel(guild, opener, config, button(), List.of(role(MENTION))));
    }

    private static TicketButton button() {
        return new TicketButton(7, true, "문의", null, "티켓 제목", "티켓 안내", Set.of(MENTION), null);
    }

    private static Role role(long id) {
        return stub(Role.class, Map.of("getIdLong", id, "getAsMention", "<@&" + id + ">"));
    }

    private static <T> T stub(Class<T> type, Map<String, Object> values) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            Object value = values.get(method.getName());
            if (value != null) {
                return value;
            }
            return switch (method.getName()) {
                case "equals" -> proxy == args[0];
                case "hashCode" -> System.identityHashCode(proxy);
                case "toString" -> type.getSimpleName();
                default -> throw new UnsupportedOperationException(method.getName());
            };
        }));
    }
}
