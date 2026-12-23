package me.mchdf.mcbot.ticket;

import java.awt.Color;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.TimeUnit;

import me.mchdf.mcbot.database.query.Ticket;
import me.mchdf.mcbot.utils.TicketType;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.concrete.Category;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.entities.channel.middleman.MessageChannel;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.requests.restaction.ChannelAction;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TicketManagement extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(TicketManagement.class);
    /** Discord 요청 하나가 이 시간 안에 처리되지 않으면 실패로 본다. 티켓은 차례로 만들기 때문에, 한 요청이 오래 밀리면 뒤의 생성도 모두 기다리게 된다. 전송을 기다리는 동안(레이트 리밋 등)에만 적용되고, 이미 보낸 요청은 HTTP 타임아웃이 끊는다. */
    private static final long REQUEST_TIMEOUT_SECONDS = 30;
    private static final String CATEGORY_ID = "848908054569418782";
    /** 티켓 채널을 볼 수 있는 운영진 역할 */
    private static final List<String> STAFF_ROLE_IDS = List.of(
            "534588186546929679", "869524858663493632", "679015675221770282", "679014559373066240");
    /** 인증된 유저 역할. 다른 유저의 티켓은 볼 수 없게 막는다. */
    private static final String VERIFIED_ROLE_ID = "702154112808124440";
    private static final Button closeBtn = Button.secondary("btn:manage:ticket-close", "티켓 닫기").withEmoji(Emoji.fromUnicode("🔒"));

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.isFromGuild()) {
            return;
        }

        MessageChannel channel = event.getChannel();

        // 티켓 서비스 시작 명령어
        if (event.getName().equals("ticket-start")) {
            if (event.getMember().hasPermission(Permission.MODERATE_MEMBERS) || event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
                EmbedBuilder builder = new EmbedBuilder()
                        .setTitle("CounterOnline Ticket Support")
                        .setColor(Color.GREEN)
                        .setDescription("""
                                카운터온라인 티켓 채널에 오신것을 환영합니다!
                                티켓 서비스는 플레이어분의 문의를 다른 문의와 섞이지 않게 하여 더 정확하고 빠른 확인 및 답변을 제공하고 있습니다.
                                서비스를 이용하시기 전에, 아래의 유의 사항을 확인 하시기 바랍니다!""")
                        .addField("[ 유의사항 ]", """
                                - 서버와 관련되지 않는 문의를 하거나 서비스를 오남용 하는 경우, 타임아웃 혹은 게임정지 및 디스코드 인증 회수 처리합니다.
                                - 문의하시려는 내용에 맞는 티켓을 열어주시기 바랍니다.
                                """, false)
                        .addField("[ 📩 ]", "일반 문의", true)
                        .addField("[ 📝 ]", "이용 정지 소명", true)
                        .addField("[ 😶 ]", "채팅 정지 문의", true)
                        .setFooter("Contact - @mchdf");
                List<Button> buttons = new ArrayList<>(List.of(
                        Button.primary("btn:manage:ticket-support", "일반 문의").withEmoji(Emoji.fromUnicode("📩")),
                        Button.primary("btn:manage:ticket-hansei", "이용 정지 소명").withEmoji(Emoji.fromUnicode("📝")),
                        Button.primary("btn:manage:ticket-chat", "채팅 정지 문의").withEmoji(Emoji.fromUnicode("😶"))
                ));
                if (SkinSupport.isAvailableIn(event.getGuild().getId())) {
                    builder.addField("[ 🖌️ ]", "스킨 지원 문의", true);
                    buttons.add(Button.primary("btn:manage:ticket-serve", "스킨 지원 문의").withEmoji(Emoji.fromUnicode("🖌️")));
                }
                channel.sendMessageEmbeds(builder.build())
                        .addComponents(ActionRow.of(buttons))
                        .queue();
                event.reply("티켓 안내문 생성이 완료되었습니다.").setEphemeral(true).queue();
            } else {
                event.reply("사용할 수 없습니다.").setEphemeral(true).queue();
            }
        }
    }

    @Override
    public void onButtonInteraction(@NotNull ButtonInteractionEvent event) {
        String button = event.getComponentId();
        MessageEmbed checker = new EmbedBuilder()
                .setTitle("티켓 사용 확인")
                .setDescription("정말 티켓을 생성하시겠습니까?\n(**티켓 오픈 후 운영진을 호출하게되며, 운영진 이외에는 티켓을 닫을 수 없습니다. 신중히 이용해주세요.**)")
                .setColor(Color.YELLOW)
                .setTimestamp(Instant.now())
                .build();
        Button ticketNo = Button.danger("btn:ticket_create_no", "아니오").withEmoji(Emoji.fromUnicode("❎"));

        switch (button) {
            case "btn:manage:ticket-support" -> event.replyEmbeds(checker).addComponents(
                    ActionRow.of(
                            Button.success("btn:normal_ticket_yes", "네").withEmoji(Emoji.fromUnicode("✅")),
                            ticketNo
                    ))
                    .setEphemeral(true)
                    .queue();
            case "btn:manage:ticket-hansei" -> event.replyEmbeds(checker).addComponents(
                    ActionRow.of(
                            Button.success("btn:hansei_ticket_yes", "네").withEmoji(Emoji.fromUnicode("✅")),
                            ticketNo
                    ))
                    .setEphemeral(true)
                    .queue();
            case "btn:manage:ticket-chat" -> event.replyEmbeds(checker).addComponents(
                    ActionRow.of(
                            Button.success("btn:chat_ticket_yes", "네").withEmoji(Emoji.fromUnicode("✅")),
                            ticketNo
                    ))
                    .setEphemeral(true)
                    .queue();
            case "btn:manage:ticket-serve" -> {
                if (event.getGuild() == null || !SkinSupport.isAvailableIn(event.getGuild().getId())) {
                    event.reply(SkinSupport.UNAVAILABLE).setEphemeral(true).queue();
                    return;
                }
                event.replyEmbeds(checker).addComponents(
                        ActionRow.of(
                                Button.success("btn:serve_ticket_yes", "네").withEmoji(Emoji.fromUnicode("✅")),
                                ticketNo
                        ))
                        .setEphemeral(true)
                        .queue();
            }
            case "btn:manage:ticket-close" -> TicketCloser.close(event);
            default -> {
            }
        }
    }

    public static ThreadChannel createTicketThread(ButtonInteractionEvent event, String threadName) {
        TextChannel thCh = event.getGuild().getTextChannelById(TicketThreads.PARENT_CHANNEL_ID);
        if (thCh == null) {
            throw new IllegalStateException("티켓 기록 채널이 없음 (" + TicketThreads.PARENT_CHANNEL_ID + ")");
        }
        return switch (event.getGuild().getBoostTier()) {
            case TIER_1 ->
                    thCh.createThreadChannel(threadName).setAutoArchiveDuration(ThreadChannel.AutoArchiveDuration.TIME_3_DAYS).timeout(REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS).complete();
            case TIER_2, TIER_3 ->
                    thCh.createThreadChannel(threadName).setAutoArchiveDuration(ThreadChannel.AutoArchiveDuration.TIME_1_WEEK).timeout(REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS).complete();
            default ->
                    thCh.createThreadChannel(threadName).setAutoArchiveDuration(ThreadChannel.AutoArchiveDuration.TIME_24_HOURS).timeout(REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS).complete();
        };
    }

    public static TextChannel createTicketChannel(ButtonInteractionEvent event, TicketType type) {
        String name = switch (type) {
            case SUPPORT -> "문의-" + event.getUser().getName();
            case HANSEI -> "이용 정지 소명-" + event.getUser().getName();
            case GAME_CHAT -> "Chat-" + event.getUser().getName();
            case SERVE -> "지원-" + event.getUser().getName();
        };

        Category category = event.getGuild().getCategoryById(CATEGORY_ID);
        if (category == null) {
            throw new IllegalStateException("티켓 카테고리가 없음 (" + CATEGORY_ID + ")");
        }

        ChannelAction<TextChannel> action = event.getGuild().createTextChannel(name)
                .setParent(category)
                .clearPermissionOverrides()
                .syncPermissionOverrides()
                .addRolePermissionOverride(event.getGuild().getPublicRole().getIdLong(), null, EnumSet.of(Permission.VIEW_CHANNEL))
                .addMemberPermissionOverride(event.getMember().getIdLong(), EnumSet.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND, Permission.MESSAGE_ATTACH_FILES), null);
        // 역할 하나가 삭제되었다고 티켓을 아예 못 만드는 일이 없도록, 없는 역할은 건너뛴다.
        for (String roleId : STAFF_ROLE_IDS) {
            if (roleExists(event.getGuild(), roleId)) {
                action = action.addRolePermissionOverride(Long.parseLong(roleId), EnumSet.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_ATTACH_FILES, Permission.MESSAGE_SEND), null);
            }
        }
        if (roleExists(event.getGuild(), VERIFIED_ROLE_ID)) {
            action = action.addRolePermissionOverride(Long.parseLong(VERIFIED_ROLE_ID), null, EnumSet.of(Permission.VIEW_CHANNEL));
        }
        return action.timeout(REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS).complete();
    }

    private static boolean roleExists(Guild guild, String roleId) {
        if (guild.getRoleById(roleId) != null) {
            return true;
        }
        LOGGER.warn("티켓 권한에 쓰는 역할이 없어 건너뜀: {}", roleId);
        return false;
    }

    /**
     * 기록용 스레드와 티켓 채널을 만들고 DB에 기록한다. 중간에 실패하면 그때까지 만든 것을 지우고 예외를 던진다.
     * 기록 없이 채널만 남으면 닫기 버튼과 대화 기록이 동작하지 않고 중복 티켓도 만들 수 있게 되기 때문이다.
     */
    private static TextChannel openTicket(ButtonInteractionEvent event, TicketType type, String threadName) {
        ThreadChannel thread = createTicketThread(event, threadName);
        TextChannel channel;
        try {
            channel = createTicketChannel(event, type);
        } catch (RuntimeException e) {
            discard(thread, "채널 생성 실패");
            throw e;
        }
        if (!Ticket.createTicket(channel, event.getUser(), type, thread.getId())) {
            discard(channel, "티켓 기록 저장 실패");
            discard(thread, "티켓 기록 저장 실패");
            throw new IllegalStateException("티켓 기록을 DB에 저장하지 못함 (channel " + channel.getId() + ")");
        }
        return channel;
    }

    /** 만들다 만 채널이나 스레드를 지운다. 지우지 못해도 원래 실패를 가리지 않도록 로그만 남긴다. */
    private static void discard(GuildChannel leftover, String reason) {
        leftover.delete().reason(reason).queue(
                done -> LOGGER.info("만들다 만 티켓 채널 정리: {} ({})", leftover.getId(), reason),
                error -> LOGGER.warn("만들다 만 티켓 채널을 지우지 못함: {} ({})", leftover.getId(), reason, error));
    }

    /**
     * 티켓 스레드와 채널을 만든다. 이벤트에 직접 응답하지 않으므로 호출한 쪽에서 결과를 알려야 한다.
     *
     * @return 같은 종류의 티켓이 이미 열려 있으면 그 채널(새로 만들지 않음), 새로 만들었으면 null
     * @throws RuntimeException 만들지 못한 경우 (만들다 만 채널과 스레드는 지운 뒤 던진다)
     */
    public static @Nullable TextChannel create(ButtonInteractionEvent event, TicketType type) {
        // 채널이 이미 사라진 기록을 먼저 지워, 남은 기록은 실제로 열려 있는 티켓만 가리키게 한다.
        Ticket.purgeMissingTickets(event.getGuild(), event.getUser(), type);
        if (Ticket.hasTicket(event.getUser(), type)) {
            TextChannel existing = Ticket.getTicketChannel(event.getUser(), type);
            if (existing != null) {
                return existing;
            }
        }
        String createAt = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
        String ticketAuthor = event.getMember().getId();

        EmbedBuilder builder = new EmbedBuilder()
                .setColor(Color.GREEN)
                .setTimestamp(new Date().toInstant());

        String threadName;
        TextChannel channel = null;

        switch (type) {
            case SUPPORT -> {
                threadName = "일반-" + event.getUser().getEffectiveName() + "-" + createAt + "-" + ticketAuthor;
                channel = openTicket(event, TicketType.SUPPORT, threadName);
                builder
                        .setTitle("문의 티켓을 오픈하였습니다.")
                        .setColor(Color.GREEN)
                        .setTimestamp(new Date().toInstant())
                        .setFooter("Powered By MCBOT")
                        .addField("[ 유의 사항 ]", """
                                - 운영진도 플레이어분과 같은 한 명의 사람입니다. 서로 간의 상호존중을 부탁드립니다.
                                - 해당 채널은 일반 문의를 하는 채널입니다. 소명문이나. 채팅 불가 관련 문의는 해당 서비스를 이용해주세요.
                                - 운영진을 향한 일방적인 비난, 욕설 및 장난 섞인 발언은 즉시 영구 정지 조치합니다.
                                - 모든 문의는 티켓 서비스의 질 향상을 위해 기록되고 있음을 미리 알립니다.
                                """, false)
                        .setDescription("문의하시기 전에 아래의 유의 사항을 꼭 읽어주시기 바랍니다.");
                LOGGER.info("'{}' 님이 '일반' 티켓을 생성함", event.getUser().getAsMention());
            }
            case HANSEI -> {
                threadName = "이용정지-" + event.getUser().getEffectiveName() + "-" + createAt + "-" + ticketAuthor;
                channel = openTicket(event, TicketType.HANSEI, threadName);
                builder
                        .setTitle("이용 정지 소명 티켓을 오픈하였습니다.")
                        .setColor(Color.GREEN)
                        .setTimestamp(new Date().toInstant())
                        .setFooter("Powered By MCBOT")
                        .addField("[ 유의 사항 ]", """
                                - 운영진도 플레이어분과 같은 한 명의 사람입니다. 서로 간의 상호존중을 부탁드립니다.
                                - 운영진을 향한 일방적인 비난, 욕설 및 장난 섞인 발언은 즉시 영구 정지 조치합니다.
                                - 모든 문의는 티켓 서비스의 질 향상을 위해 기록되고 있음을 미리 알립니다.

                                - 이용 정지에 대한 소명은 최소 400자 내외로 최대한 육하원칙에 맞게끔 작성해주시기를 바랍니다.
                                - 운영진의 확인이 조금 늦을 수 있습니다. 이 점, 양해 부탁드립니다.
                                """, false)
                        .setDescription("문의하시기 전에 아래의 유의 사항을 꼭 읽어주시기 바랍니다.");
                LOGGER.info("'{}' 님이 '이용 정지' 티켓을 생성함", event.getUser().getAsMention());
            }
            case GAME_CHAT -> {
                threadName = "채금-" + event.getUser().getEffectiveName() + "-" + createAt + "-" + ticketAuthor;
                channel = openTicket(event, TicketType.GAME_CHAT, threadName);
                builder
                        .setTitle("채팅 정지 문의 티켓을 오픈하였습니다.")
                        .setColor(Color.GREEN)
                        .setTimestamp(new Date().toInstant())
                        .setFooter("Powered By MCBOT")
                        .addField("[ 유의 사항 ]", """
                                        - 채팅의 문맥상 고의가 아니었더라도, 경우에 따라 해명이 필요할 수 있습니다.
                                        - 자신의 마지막 채팅을 기억한다면, 해당 채팅에 대한 해명을 해주시면 빠른 처리가 가능합니다.
                                        """,
                                false)
                        .setDescription("문의하시기 전에 아래의 유의 사항을 꼭 읽어주시기 바랍니다.");
                LOGGER.info("'{}' 님이 '채금' 티켓을 생성함", event.getUser().getAsMention());
            }
            case SERVE -> {
                threadName = "지원-" + event.getUser().getEffectiveName() + "-" + createAt + "-" + ticketAuthor;
                channel = openTicket(event, TicketType.SERVE, threadName);
                builder
                        .setTitle("스킨, 모델 지원 문의 티켓을 오픈하였습니다.")
                        .setColor(Color.GREEN)
                        .setTimestamp(new Date().toInstant())
                        .setFooter("Powered By MCBOT")
                        .addField("[ 유의 사항 ]", """
                                        - 해당 티켓은 담당 운영진의 확인 및 서버 적용 전까지 닫지 않습니다.
                                        - 스킨 지원을 하실때에는 `원본무기, 제출하신 스킨 이름` 을 작성해주시고 해당 모델링 파일을 `(bbmodel)` 파일로 제출해주세요.
                                        - 스킨 지원 조건은 아래와 같습니다.
                                        """,
                                false)
                        .addField("[ 지원 조건 ]", "```엘리먼트 - 200개 이하\n텍스쳐 - 1024px 이하```", false)
                        .addField("\u0020", "- 본 조건으로 모델링 심사 제한이 설정되어 있지만, 일부 추가적인 조건으로 인해 제출하신 모델링 심사가 제한될 수 있습니다.", false)
                        .setDescription("문의하시기 전에 아래의 유의 사항을 꼭 읽어주시기 바랍니다.");
                LOGGER.info("'{}' 님이 '지원' 티켓을 생성함", event.getUser().getAsMention());
            }
            default -> {
            }
        }
        channel.sendMessage(event.getMember().getAsMention()).queue();
        String channelId = channel.getId();
        channel.sendMessageEmbeds(builder.build()).addComponents(ActionRow.of(closeBtn)).queue(null,
                error -> LOGGER.error("티켓 안내문(닫기 버튼)을 보내지 못함: {}", channelId, error));
        return null;
    }
}
