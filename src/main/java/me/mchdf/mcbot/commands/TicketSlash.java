package me.mchdf.mcbot.commands;

import java.awt.Color;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.ticket.TicketManagement;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.buttons.Button;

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

        MessageEmbed checker = new EmbedBuilder()
            .setTitle("티켓 사용 확인")
            .setDescription("정말 티켓을 생성하시겠습니까?")
            .setColor(Color.YELLOW)
            .setTimestamp(Instant.now())
        .build();
        Button ticketNo = Button.danger("btn:ticket_create_no", "아니오").withEmoji(Emoji.fromUnicode("❎"));

        switch (type) {
            case "ticket:normal":
                event.replyEmbeds(checker).addActionRow(
                        Button.success("btn:normal_ticket_yes", "네").withEmoji(Emoji.fromUnicode("✅")),
                        ticketNo).setEphemeral(true).queue();
                break;
            case "ticket:hansei":
                event.replyEmbeds(checker).addActionRow(
                        Button.success("btn:hansei_ticket_yes", "네").withEmoji(Emoji.fromUnicode("✅")),
                        ticketNo).setEphemeral(true).queue();
                break;
            case "ticket:chat":
                event.replyEmbeds(checker).addActionRow(
                        Button.success("btn:chat_ticket_yes", "네").withEmoji(Emoji.fromUnicode("✅")),
                        ticketNo).setEphemeral(true).queue();
                break;
            default:
                break;
        }
    }

    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        EmbedBuilder builder = new EmbedBuilder()
        .setTitle( "티켓 생성 완료")
        .setDescription("요청하신 티켓 생성이 완료되었습니다.")
        .setColor(Color.GREEN)
        .setTimestamp(Instant.now());

        switch (event.getComponent().getId()) {
            case "btn:normal_ticket_yes":
                event.editMessageEmbeds(builder.build()).setComponents().queue();
                TicketManagement.defaultSupport(event);
                break;
            case "btn:hansei_ticket_yes":
                event.editMessageEmbeds(builder.build()).setComponents().queue();
                TicketManagement.hanseiSupport(event);
                break;
            case "btn:chat_ticket_yes":
                event.editMessageEmbeds(builder.build()).setComponents().queue();
                TicketManagement.gameChatSupport(event);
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
