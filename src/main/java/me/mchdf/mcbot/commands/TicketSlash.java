package me.mchdf.mcbot.commands;

import java.awt.Color;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeoutException;

import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.ticket.SkinSupport;
import me.mchdf.mcbot.ticket.TicketManagement;
import me.mchdf.mcbot.utils.TicketType;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class TicketSlash extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(TicketSlash.class);

    /** 생성이 진행 중인 (유저, 티켓 종류) */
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
    
    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("ticket")) {
            return;
        }

        if(!event.getMember().getRoles().contains(event.getGuild().getRoleById("702154112808124440"))) {
            event.reply("인증되지 않았거나, 인증이 해제되어 있습니다. (사용 불가)").setEphemeral(true).queue();
            LOGGER.info("인증이 되어있지 않거나, 해제된 유저가 티켓 사용을 시도함 (사용 불가)");
            return;
        }

        String type = event.getOption("type").getAsString();

        EmbedBuilder checker = new EmbedBuilder()
            .setTitle("티켓 사용 확인")
            .setDescription("정말 티켓을 생성하시겠습니까?")
            .setColor(Color.YELLOW)
            .setTimestamp(Instant.now());
        Button ticketNo = Button.danger("btn:ticket_create_no", "아니오").withEmoji(Emoji.fromUnicode("❎"));

        switch (type) {
            case "slash:type:ticket:normal" -> {
                checker.addField("[ 생성할 티켓 ]", "일반 문의", true);
                event.replyEmbeds(checker.build()).addComponents(
                        ActionRow.of(
                                Button.success("btn:normal_ticket_yes", "네").withEmoji(Emoji.fromUnicode("✅")),
                                ticketNo
                        )
                ).setEphemeral(true).queue();
            }
            case "slash:type:ticket:hansei" -> {
                checker.addField("[ 생성할 티켓 ]", "이용 정지 소명", true);
                event.replyEmbeds(checker.build()).addComponents(
                    ActionRow.of(
                        Button.success("btn:hansei_ticket_yes", "네").withEmoji(Emoji.fromUnicode("✅")),
                        ticketNo
                    )
                ).setEphemeral(true).queue();
            }
            case "slash:type:ticket:chat" -> {
                checker.addField("[ 생성할 티켓 ]", "채팅 정지 문의", true);
                event.replyEmbeds(checker.build()).addComponents(
                        ActionRow.of(
                                Button.success("btn:chat_ticket_yes", "네").withEmoji(Emoji.fromUnicode("✅")),
                                ticketNo
                        )
                ).setEphemeral(true).queue();
            }
            case "slash:type:ticket:serve" -> {
                if (!SkinSupport.isAvailableIn(event.getGuild().getId())) {
                    event.reply(SkinSupport.UNAVAILABLE).setEphemeral(true).queue();
                    return;
                }
                checker.addField("[ 생성할 티켓 ]", "스킨 지원 문의", true);
                event.replyEmbeds(checker.build()).addComponents(
                        ActionRow.of(
                                Button.success("btn:serve_ticket_yes", "네").withEmoji(Emoji.fromUnicode("✅")),
                                ticketNo
                        )
                ).setEphemeral(true).queue();
            }
            default -> {
            }
        }
    }

    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        switch (event.getComponentId()) {
            case "btn:normal_ticket_yes":
                createTicket(event, TicketType.SUPPORT);
                break;
            case "btn:hansei_ticket_yes":
                createTicket(event, TicketType.HANSEI);
                break;
            case "btn:chat_ticket_yes":
                createTicket(event, TicketType.GAME_CHAT);
                break;
            case "btn:serve_ticket_yes":
                // 확인 창을 띄워 둔 사이에 설정이 바뀌었을 수 있다.
                if (event.getGuild() == null || !SkinSupport.isAvailableIn(event.getGuild().getId())) {
                    event.reply(SkinSupport.UNAVAILABLE).setEphemeral(true).queue();
                    break;
                }
                createTicket(event, TicketType.SERVE);
                break;
            case "btn:ticket_create_no":
                event.editMessageEmbeds(
                    new EmbedBuilder()
                        .setTitle("취소됨")
                        .setColor(Color.RED)
                        .setTimestamp(Instant.now())
                        .setDescription("작업이 취소되었습니다.")
                    .build()
                    ).setComponents().queue();
                break;
            default:
                break;
        }
    }

    /**
     * 스레드와 채널을 만드는 데 3초가 넘게 걸릴 수 있으므로, 먼저 버튼 응답을 예약한 뒤 결과로 확인 메시지를 바꾼다.
     */
    private static void createTicket(ButtonInteractionEvent event, TicketType type) {
        event.deferEdit().queue();
        // 확인 버튼을 연달아 누르면 두 번째 요청이 "생성 완료" 안내를 "이미 열린 티켓"으로 덮어쓰므로, 처리 중인 요청은 무시한다.
        String key = event.getUser().getId() + ":" + type;
        if (!IN_PROGRESS.add(key)) {
            return;
        }
        try {
            TICKET_EXECUTOR.execute(() -> {
                try {
                    createTicketNow(event, type);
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

    private static void createTicketNow(ButtonInteractionEvent event, TicketType type) {
        EmbedBuilder result = new EmbedBuilder().setTimestamp(Instant.now());
        try {
            TextChannel existing = TicketManagement.create(event, type);
            if (existing != null) {
                result.setTitle("이미 열린 티켓이 있어요")
                        .setDescription("이미 채널이 열려있어요! " + existing.getAsMention())
                        .setColor(Color.YELLOW);
            } else {
                result.setTitle("티켓 생성 완료")
                        .setDescription("요청하신 티켓 생성이 완료되었습니다.")
                        .setColor(Color.GREEN);
            }
        } catch (Exception e) {
            LOGGER.error("티켓 생성 실패: user={}, type={}", event.getUser().getId(), type, e);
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
