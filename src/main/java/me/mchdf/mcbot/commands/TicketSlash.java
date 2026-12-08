package me.mchdf.mcbot.commands;

import java.awt.Color;
import java.time.Instant;

import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.ticket.TicketManagement;
import me.mchdf.mcbot.utils.TicketType;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class TicketSlash extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(TicketSlash.class);
    
    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("ticket")) {
            return;
        }

        if(!event.getMember().getRoles().contains(event.getGuild().getRoleById("702154112808124440"))) {
            event.reply("인증되지 않았거나, 인증이 해제되어 있습니다. (사용 불가)").setEphemeral(true).queue();
            LOGGER.info("인증이 되어있지 않거나, 해제된 유저가 티켓 사용을 시도함 (사용 불가)");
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
        EmbedBuilder builder = new EmbedBuilder()
        .setTitle("티켓 생성 완료")
        .setDescription("요청하신 티켓 생성이 완료되었습니다.")
        .setColor(Color.GREEN)
        .setTimestamp(Instant.now());

        switch (event.getComponentId()) {
            case "btn:normal_ticket_yes":
                TicketManagement.create(event, TicketType.SUPPORT);
                event.editMessageEmbeds(builder.build()).setComponents().queue();
                break;
            case "btn:hansei_ticket_yes":
                TicketManagement.create(event, TicketType.HANSEI);
                event.editMessageEmbeds(builder.build()).setComponents().queue();
                break;
            case "btn:chat_ticket_yes":
                TicketManagement.create(event, TicketType.GAME_CHAT);
                event.editMessageEmbeds(builder.build()).setComponents().queue();
                break;
            case "btn:serve_ticket_yes":
                TicketManagement.create(event, TicketType.SERVE);
                event.editMessageEmbeds(builder.build()).setComponents().queue();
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
            default:
                break;
        }
    }
}
