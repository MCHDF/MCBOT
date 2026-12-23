package me.mchdf.mcbot.ticket;

import java.awt.Color;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import me.mchdf.mcbot.database.query.Ticket;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.IMentionable;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.channel.concrete.Category;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.exceptions.InsufficientPermissionException;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.requests.restaction.ChannelAction;
import net.dv8tion.jda.api.utils.messages.MessageCreateBuilder;
import net.dv8tion.jda.api.utils.messages.MessageCreateData;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 티켓 채널과 기록용 스레드를 만든다. */
public class TicketManagement extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(TicketManagement.class);
    /** Discord 요청 하나가 이 시간 안에 처리되지 않으면 실패로 본다. 티켓은 차례로 만들기 때문에, 한 요청이 오래 밀리면 뒤의 생성도 모두 기다리게 된다. 전송을 기다리는 동안(레이트 리밋 등)에만 적용되고, 이미 보낸 요청은 HTTP 타임아웃이 끊는다. */
    private static final long REQUEST_TIMEOUT_SECONDS = 30;
    /** 이미 열린 티켓에도 붙어 있으므로 바꾸지 않는다. */
    private static final String CLOSE_ID = "btn:manage:ticket-close";
    private static final Button closeBtn = Button.secondary(CLOSE_ID, "티켓 닫기").withEmoji(Emoji.fromUnicode("🔒"));

    /** 봇이 서버에서 갖고 있어야 티켓을 만들 수 있는 권한. 채널 보기가 없으면 다른 사람에게서 티켓을 숨길 수도 없다. */
    private static final List<Permission> REQUIRED = List.of(Permission.VIEW_CHANNEL, Permission.MANAGE_CHANNEL,
            Permission.MESSAGE_SEND, Permission.MESSAGE_EMBED_LINKS);
    /** 티켓을 연 사람과 담당자가 티켓 채널에서 갖는 권한 */
    private static final Set<Permission> PARTICIPANT = EnumSet.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND,
            Permission.MESSAGE_ATTACH_FILES, Permission.MESSAGE_HISTORY);
    /** 봇이 티켓 채널에서 갖는 권한 */
    private static final Set<Permission> SELF = EnumSet.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND,
            Permission.MESSAGE_EMBED_LINKS, Permission.MESSAGE_ATTACH_FILES, Permission.MESSAGE_HISTORY,
            Permission.MANAGE_CHANNEL, Permission.MESSAGE_MENTION_EVERYONE);
    private static final Permission[] LOGGING = {Permission.VIEW_CHANNEL, Permission.CREATE_PUBLIC_THREADS, Permission.MESSAGE_SEND_IN_THREADS};

    @Override
    public void onButtonInteraction(@NotNull ButtonInteractionEvent event) {
        if (event.getComponentId().equals(CLOSE_ID)) {
            TicketCloser.close(event);
        }
    }

    /**
     * 티켓 스레드와 채널을 만든다. 응답을 기다리므로 이벤트 스레드에서 부르지 않는다.
     * 멤버가 만들 수 있는지는 {@link TicketAccess#denial}로 미리 확인해야 한다.
     *
     * @return 같은 버튼으로 연 티켓이 이미 있으면 그 채널(새로 만들지 않음), 새로 만들었으면 null
     * @throws InsufficientPermissionException 봇에 필요한 권한이 없는 경우
     * @throws RuntimeException 만들지 못한 경우 (만들다 만 채널과 스레드는 지운 뒤 던진다)
     */
    public static @Nullable TextChannel create(@NotNull Guild guild, @NotNull Member member, @NotNull TicketConfig config, @NotNull TicketButton button) {
        // 채널이 이미 사라진 기록을 먼저 지워, 남은 기록은 실제로 열려 있는 티켓만 가리키게 한다.
        Ticket.purgeMissingTickets(guild, member.getUser(), button.id());
        if (Ticket.hasTicket(guild, member.getUser(), button.id())) {
            TextChannel existing = Ticket.getTicketChannel(guild, member.getUser(), button.id());
            if (existing != null) {
                return existing;
            }
        }
        for (Permission permission : REQUIRED) {
            if (!guild.getSelfMember().hasPermission(permission)) {
                throw new InsufficientPermissionException(guild, permission);
            }
        }
        List<Role> mentioned = roles(guild, button.mentionRoleIds());
        // 문구에 문제가 있으면 채널을 만들기 전에 실패하도록 먼저 만들어 둔다.
        MessageCreateData notice = notice(member, mentioned, button);
        TextChannel channel = openTicket(guild, member, config, button, mentioned);
        LOGGER.info("'{}' 님이 '{}' 티켓을 생성함 (guild {}, channel {})",
                member.getUser().getName(), button.label(), guild.getId(), channel.getId());
        try {
            channel.sendMessage(notice).queue(null,
                    error -> LOGGER.error("티켓 안내문(닫기 버튼)을 보내지 못함: {}", channel.getId(), error));
        } catch (RuntimeException e) {
            LOGGER.error("티켓 안내문(닫기 버튼)을 보내지 못함: {}", channel.getId(), e);
        }
        return null;
    }

    /** 티켓 채널의 첫 글. 연 사람과 멘션할 역할에 알림이 가도록 허용 멘션을 직접 정한다. */
    static MessageCreateData notice(IMentionable opener, Collection<? extends IMentionable> mentioned, TicketButton button) {
        StringBuilder mentions = new StringBuilder(opener.getAsMention());
        mentioned.forEach(role -> mentions.append(' ').append(role.getAsMention()));
        return new MessageCreateBuilder()
                .setContent(mentions.toString())
                .setAllowedMentions(EnumSet.of(Message.MentionType.USER, Message.MentionType.ROLE))
                .setEmbeds(new EmbedBuilder()
                        .setTitle(button.ticketTitle())
                        .setDescription(button.ticketMessage())
                        .setColor(Color.GREEN)
                        .setTimestamp(Instant.now())
                        .build())
                .setComponents(ActionRow.of(closeBtn))
                .build();
    }

    /**
     * 기록용 스레드와 티켓 채널을 만들고 DB에 기록한다. 중간에 실패하면 그때까지 만든 것을 지우고 예외를 던진다.
     * 기록 없이 채널만 남으면 닫기 버튼과 대화 기록이 동작하지 않고 중복 티켓도 만들 수 있게 되기 때문이다.
     */
    private static TextChannel openTicket(Guild guild, Member member, TicketConfig config, TicketButton button, List<Role> mentioned) {
        ThreadChannel thread = createThread(guild, config.logChannelId(),
                TicketNames.thread(button.label(), member.getUser().getEffectiveName(), LocalDate.now(), member.getId()));
        TextChannel channel;
        try {
            channel = createChannel(guild, member, config, button, mentioned);
        } catch (RuntimeException e) {
            discard(thread, "채널 생성 실패");
            throw e;
        }
        if (!Ticket.createTicket(channel, member.getUser(), button, thread)) {
            discard(channel, "티켓 기록 저장 실패");
            discard(thread, "티켓 기록 저장 실패");
            throw new IllegalStateException("티켓 기록을 DB에 저장하지 못함 (channel " + channel.getId() + ")");
        }
        return channel;
    }

    /**
     * 대화를 옮겨 적을 스레드를 만든다. 기록 채널에 문제가 있어도 문의는 받을 수 있도록, 만들지 못하면 로그만 남긴다.
     *
     * @return 기록 채널을 정하지 않았거나 스레드를 만들지 못했으면 null
     */
    private static @Nullable ThreadChannel createThread(Guild guild, @Nullable Long logChannelId, String name) {
        if (logChannelId == null) {
            return null;
        }
        TextChannel parent = guild.getTextChannelById(logChannelId);
        if (parent == null || !guild.getSelfMember().hasPermission(parent, LOGGING)) {
            LOGGER.warn("티켓 기록 채널이 없거나 스레드를 쓸 권한이 없어 기록 없이 티켓을 엶 (guild {}, channel {})", guild.getId(), logChannelId);
            return null;
        }
        ThreadChannel.AutoArchiveDuration archiveAfter = switch (guild.getBoostTier()) {
            case TIER_1 -> ThreadChannel.AutoArchiveDuration.TIME_3_DAYS;
            case TIER_2, TIER_3 -> ThreadChannel.AutoArchiveDuration.TIME_1_WEEK;
            default -> ThreadChannel.AutoArchiveDuration.TIME_24_HOURS;
        };
        try {
            return parent.createThreadChannel(name).setAutoArchiveDuration(archiveAfter)
                    .timeout(REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS).complete();
        } catch (RuntimeException e) {
            LOGGER.warn("티켓 기록 스레드를 만들지 못해 기록 없이 티켓을 엶 (guild {}, channel {})", guild.getId(), logChannelId, e);
            return null;
        }
    }

    static TextChannel createChannel(Guild guild, Member member, TicketConfig config, TicketButton button, List<Role> mentioned) {
        Category category = config.categoryId() == null ? null : guild.getCategoryById(config.categoryId());
        if (category == null && config.categoryId() != null) {
            LOGGER.warn("티켓 카테고리가 없어 카테고리 없이 만듦 (guild {}, category {})", guild.getId(), config.categoryId());
        }

        // 카테고리의 권한은 가져오지 않는다. 카테고리를 볼 수 있는 역할이 남의 티켓까지 보게 되기 때문이다.
        Set<Permission> own = guild.getSelfMember().getPermissions();
        ChannelAction<TextChannel> action = guild
                .createTextChannel(TicketNames.channel(button.label(), member.getUser().getName()), category)
                .addRolePermissionOverride(guild.getPublicRole().getIdLong(), null, EnumSet.of(Permission.VIEW_CHANNEL));
        Set<Role> staff = new LinkedHashSet<>(roles(guild, config.staffRoleIds()));
        staff.addAll(mentioned);
        for (Role role : staff) {
            action = action.addRolePermissionOverride(role.getIdLong(), grantable(PARTICIPANT, own), null);
        }
        return action
                .addMemberPermissionOverride(member.getIdLong(), grantable(PARTICIPANT, own), null)
                .addMemberPermissionOverride(guild.getSelfMember().getIdLong(), grantable(SELF, own), null)
                .timeout(REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS).complete();
    }

    /** 봇은 서버에서 자기가 가진 권한만 채널에 줄 수 있다. 하나라도 섞이면 채널을 아예 만들 수 없으므로 없는 권한은 뺀다. */
    static Set<Permission> grantable(Set<Permission> wanted, Set<Permission> own) {
        return wanted.stream().filter(own::contains).collect(Collectors.toCollection(() -> EnumSet.noneOf(Permission.class)));
    }

    /** 역할 하나가 삭제되었다고 티켓을 아예 못 만드는 일이 없도록, 없는 역할은 건너뛴다. */
    private static List<Role> roles(Guild guild, Collection<Long> roleIds) {
        return roleIds.stream().sorted()
                // @everyone에 채널을 열어 주면 모두가 남의 티켓을 보게 된다.
                .filter(roleId -> roleId != guild.getIdLong())
                .map(roleId -> {
                    Role role = guild.getRoleById(roleId);
                    if (role == null) {
                        LOGGER.warn("티켓에 쓰는 역할이 없어 건너뜀 (guild {}, role {})", guild.getId(), roleId);
                    }
                    return role;
                })
                .filter(role -> role != null)
                .toList();
    }

    /** 만들다 만 채널이나 스레드를 지운다. 지우지 못해도 원래 실패를 가리지 않도록 로그만 남긴다. */
    private static void discard(@Nullable GuildChannel leftover, String reason) {
        if (leftover == null) {
            return;
        }
        try {
            leftover.delete().reason(reason).queue(
                    done -> LOGGER.info("만들다 만 티켓 채널 정리: {} ({})", leftover.getId(), reason),
                    error -> LOGGER.warn("만들다 만 티켓 채널을 지우지 못함: {} ({})", leftover.getId(), reason, error));
        } catch (RuntimeException e) {
            LOGGER.warn("만들다 만 티켓 채널을 지우지 못함: {} ({})", leftover.getId(), reason, e);
        }
    }
}
