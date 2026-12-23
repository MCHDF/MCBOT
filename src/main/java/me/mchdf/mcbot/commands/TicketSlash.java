package me.mchdf.mcbot.commands;

import java.awt.Color;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeoutException;

import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.database.query.TicketConfigs;
import me.mchdf.mcbot.ticket.TicketAccess;
import me.mchdf.mcbot.ticket.TicketButton;
import me.mchdf.mcbot.ticket.TicketConfig;
import me.mchdf.mcbot.ticket.TicketManagement;
import me.mchdf.mcbot.ticket.TicketPanels;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.exceptions.InsufficientPermissionException;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.callbacks.IReplyCallback;

/** 티켓 명령어와 안내문의 버튼. 설정을 확인하고 한 번 더 물어본 뒤 {@link TicketManagement}로 티켓을 만든다. */
public class TicketSlash extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(TicketSlash.class);
    private static final String CANCEL_ID = "btn:ticket_create_no";

    /** 생성이 진행 중인 (길드, 유저, 버튼) */
    private static final Set<String> IN_PROGRESS = ConcurrentHashMap.newKeySet();

    /**
     * 티켓 생성은 스레드와 채널을 만드는 요청을 기다리므로 이벤트 스레드 밖에서 돌린다.
     * 스레드를 하나만 써서 차례로 처리한다: 버튼을 연달아 눌러도 "이미 열린 티켓" 확인이 겹치지 않아 중복 생성되지 않는다.
     */
    private static final ExecutorService TICKET_EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "ticket-create");
        thread.setDaemon(true);
        return thread;
    });

    /** 설정을 읽고 안내하는 일은 티켓 생성을 기다리지 않도록 따로 돌린다. */
    private static final ExecutorService LOOKUP_EXECUTOR = Executors.newVirtualThreadPerTaskExecutor();

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        Guild guild = event.getGuild();
        Member member = event.getMember();
        if (guild == null || member == null) {
            return;
        }
        switch (event.getName()) {
            case "ticket" -> lookup(event, () -> showButtons(event, guild, member));
            case "ticket-start" -> {
                // 명령어의 기본 권한은 서버의 연동 설정에서 풀 수 있으므로 여기서도 확인한다 (관리자는 모든 권한을 가진 것으로 계산된다)
                if (!member.hasPermission(Permission.MANAGE_SERVER)) {
                    event.reply("티켓 안내문을 올리려면 서버 관리 권한이 필요합니다.").setEphemeral(true).queue();
                    return;
                }
                if (event.getChannelType() != ChannelType.TEXT) {
                    event.reply("티켓 안내문은 일반 텍스트 채널에만 올릴 수 있습니다.").setEphemeral(true).queue();
                    return;
                }
                TextChannel channel = event.getChannel().asTextChannel();
                lookup(event, () -> postPanel(event, channel));
            }
            default -> {
            }
        }
    }

    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        String componentId = event.getComponentId();
        if (componentId.equals(CANCEL_ID)) {
            event.editMessageEmbeds(
                    new EmbedBuilder()
                        .setTitle("취소됨")
                        .setColor(Color.RED)
                        .setTimestamp(Instant.now())
                        .setDescription("작업이 취소되었습니다.")
                    .build()
                    ).setComponents().queue();
            return;
        }
        Guild guild = event.getGuild();
        Member member = event.getMember();
        if (guild == null || member == null) {
            return;
        }
        if (TicketAccess.isOpenButton(componentId)) {
            lookup(event, () -> askToCreate(event, guild, member));
        } else if (componentId.startsWith(TicketAccess.CONFIRM_PREFIX)) {
            createTicket(event, guild, member);
        }
    }

    /** 나에게만 보이는 답을 예약한 뒤 이벤트 스레드 밖에서 처리한다. DB가 늦어도 3초 안에 응답해야 하는 제한에 걸리지 않는다. */
    private static void lookup(IReplyCallback event, Runnable task) {
        event.deferReply(true).queue();
        LOOKUP_EXECUTOR.execute(() -> {
            try {
                task.run();
            } catch (Exception e) {
                LOGGER.error("티켓 요청 처리 실패", e);
                answer(event, "요청을 처리하는 중에 문제가 발생했습니다. 잠시 후에 다시 시도해 주세요.");
            }
        });
    }

    /** 역할 이름을 보여 주는 안내도 있으므로 멘션은 울리지 않게 한다. */
    private static void answer(IReplyCallback event, String text) {
        event.getHook().editOriginal(text).setAllowedMentions(List.of()).queue(null,
                error -> LOGGER.warn("티켓 안내를 보내지 못함", error));
    }

    private static void showButtons(SlashCommandInteractionEvent event, Guild guild, Member member) {
        TicketConfig config = TicketConfigs.load(guild.getIdLong());
        String denial = TicketAccess.denial(config, member);
        if (denial != null) {
            answer(event, denial);
            return;
        }
        List<ActionRow> buttons = TicketPanels.buttons(config);
        if (buttons.isEmpty()) {
            answer(event, "이 서버에는 만들 수 있는 티켓이 없습니다.");
            return;
        }
        if (config.buttons().stream().noneMatch(TicketButton::enabled)) {
            answer(event, "지금은 받는 티켓이 없습니다.");
            return;
        }
        event.getHook().editOriginal("어떤 티켓을 만들까요?").setComponents(buttons).queue(null, error -> {
            LOGGER.error("티켓 버튼을 보여 주지 못함 (guild {})", guild.getId(), error);
            answer(event, "티켓 버튼을 보여 주지 못했습니다. 서버 관리자에게 알려 주세요.");
        });
    }

    private static void postPanel(SlashCommandInteractionEvent event, TextChannel channel) {
        TicketConfig config = TicketConfigs.load(channel.getGuild().getIdLong());
        if (config == null) {
            answer(event, "티켓 설정을 읽지 못했습니다. 잠시 후에 다시 시도해 주세요.");
            return;
        }
        // 한 번도 저장하지 않은 서버는 꺼져 있는 기본 설정을 받는다.
        if (!config.enabled() || TicketPanels.buttons(config).isEmpty()) {
            answer(event, "아직 티켓을 쓸 준비가 되지 않았습니다. 관리 홈페이지에서 티켓을 켜고 버튼을 만든 뒤 다시 시도해 주세요.");
            return;
        }
        try {
            TicketPanels.post(channel, config);
            answer(event, "티켓 안내문 생성이 완료되었습니다.");
        } catch (InsufficientPermissionException e) {
            answer(event, missingPermission(e) + " 권한을 준 뒤 다시 시도해 주세요.");
        } catch (RuntimeException e) {
            LOGGER.error("티켓 안내문을 올리지 못함 (guild {}, channel {})", channel.getGuild().getId(), channel.getId(), e);
            answer(event, "티켓 안내문을 올리지 못했습니다. 잠시 후에 다시 시도해 주세요.");
        }
    }

    private static void askToCreate(ButtonInteractionEvent event, Guild guild, Member member) {
        TicketConfig config = TicketConfigs.load(guild.getIdLong());
        String denial = TicketAccess.denial(config, member);
        if (denial != null) {
            answer(event, denial);
            return;
        }
        TicketButton button = TicketAccess.find(config, event.getComponentId());
        String buttonDenial = TicketAccess.buttonDenial(button, event.getComponentId());
        if (buttonDenial != null) {
            answer(event, buttonDenial);
            return;
        }
        event.getHook().editOriginalEmbeds(new EmbedBuilder()
                        .setTitle("티켓 사용 확인")
                        .setDescription("정말 티켓을 생성하시겠습니까?\n(**티켓 오픈 후 운영진을 호출하게되며, 운영진 이외에는 티켓을 닫을 수 없습니다. 신중히 이용해주세요.**)")
                        .addField("[ 생성할 티켓 ]", button.label(), true)
                        .setColor(Color.YELLOW)
                        .setTimestamp(Instant.now())
                        .build())
                .setComponents(ActionRow.of(
                        Button.success(TicketAccess.CONFIRM_PREFIX + button.id(), "네").withEmoji(Emoji.fromUnicode("✅")),
                        Button.danger(CANCEL_ID, "아니오").withEmoji(Emoji.fromUnicode("❎"))))
                .queue(null, error -> LOGGER.warn("티켓 확인 창을 보여 주지 못함", error));
    }

    /**
     * 스레드와 채널을 만드는 데 3초가 넘게 걸릴 수 있으므로, 먼저 버튼 응답을 예약한 뒤 결과로 확인 메시지를 바꾼다.
     */
    private static void createTicket(ButtonInteractionEvent event, Guild guild, Member member) {
        event.deferEdit().queue();
        // 확인 버튼을 연달아 누르면 두 번째 요청이 "생성 완료" 안내를 "이미 열린 티켓"으로 덮어쓰므로, 처리 중인 요청은 무시한다.
        String key = guild.getId() + ":" + member.getId() + ":" + event.getComponentId();
        if (!IN_PROGRESS.add(key)) {
            return;
        }
        try {
            TICKET_EXECUTOR.execute(() -> {
                try {
                    createTicketNow(event, guild, member);
                } finally {
                    IN_PROGRESS.remove(key);
                }
            });
        } catch (RuntimeException e) {
            IN_PROGRESS.remove(key);
            throw e;
        }
    }

    private static boolean isTimeout(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof TimeoutException) {
                return true;
            }
        }
        return false;
    }

    private static String missingPermission(InsufficientPermissionException e) {
        return "봇에 `" + e.getPermission().getName() + "` 권한이 없습니다.";
    }

    private static void createTicketNow(ButtonInteractionEvent event, Guild guild, Member member) {
        EmbedBuilder result = new EmbedBuilder().setTimestamp(Instant.now());
        try {
            // 확인 창을 띄워 둔 사이에 설정이 바뀌었을 수 있으므로 처음부터 다시 확인한다.
            TicketConfig config = TicketConfigs.load(guild.getIdLong());
            String denial = TicketAccess.denial(config, member);
            TicketButton button = denial == null ? TicketAccess.find(config, event.getComponentId()) : null;
            if (denial == null) {
                denial = TicketAccess.buttonDenial(button, event.getComponentId());
            }
            if (denial != null) {
                result.setTitle("티켓을 만들 수 없어요")
                        .setDescription(denial)
                        .setColor(Color.RED);
            } else {
                TextChannel existing = TicketManagement.create(guild, member, config, button);
                if (existing != null) {
                    result.setTitle("이미 열린 티켓이 있어요")
                            .setDescription("이미 채널이 열려있어요! " + existing.getAsMention())
                            .setColor(Color.YELLOW);
                } else {
                    result.setTitle("티켓 생성 완료")
                            .setDescription("요청하신 티켓 생성이 완료되었습니다.")
                            .setColor(Color.GREEN);
                }
            }
        } catch (InsufficientPermissionException e) {
            LOGGER.warn("봇 권한이 모자라 티켓을 만들지 못함: guild={}, permission={}", guild.getId(), e.getPermission());
            result.setTitle("티켓 생성 실패")
                    .setDescription(missingPermission(e) + " 서버 관리자에게 알려 주세요.")
                    .setColor(Color.RED);
        } catch (Exception e) {
            LOGGER.error("티켓 생성 실패: guild={}, user={}, button={}", guild.getId(), member.getId(), event.getComponentId(), e);
            String reason = isTimeout(e)
                    ? "Discord의 응답이 늦어져 티켓을 만들지 못했습니다."
                    : "티켓을 만드는 중에 문제가 발생했습니다.";
            result.setTitle("티켓 생성 실패")
                    .setDescription(reason + "\n잠시 후에 다시 시도해 주세요. 계속 실패하면 운영진에게 문의해 주세요.")
                    .setColor(Color.RED);
        }
        event.getHook().editOriginalEmbeds(result.build()).setComponents().queue();
    }
}
