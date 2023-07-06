package me.mchdf.mcbot.game;

import java.awt.Color;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.ActionRow;
import net.dv8tion.jda.api.interactions.components.buttons.Button;

public class BlackJack extends ListenerAdapter {

    private static final List<String> DECK = new ArrayList<>(
        Arrays.asList(
            "♥️A", "♥️2", "♥️3", "♥️4", "♥️5", "♥️6", "♥️7", "♥️8","♥️9", "♥️10", "♥️J", "♥️Q", "♥️K",
            "♠️A", "♠️2", "♠️3", "♠️4", "♠️5", "♠️6", "♠️7", "♠️8","♠️9", "♠️10", "♠️J", "♠️Q", "♠️K",
            "♦️A", "♦️2", "♦️3", "♦️4", "♦️5", "♦️6", "♦️7", "♦️8","♦️9", "♦️10", "♦️J", "♦️Q", "♦️K",
            "♣️A", "♣️2", "♣️3", "♣️4", "♣️5", "♣️6", "♣️7", "♣️8","♣️9", "♣️10", "♣️J", "♣️Q", "♣️K"
        )
    );

    private static HashMap<String, List<String>> user_cards = new HashMap<>();
    private static HashMap<String, List<String>> bot_cards = new HashMap<>();
    
    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("blackjack")) {
            return;
        }

        EmbedBuilder builder = new EmbedBuilder()
        .setTitle("BlackJack")
        .setDescription("시작 버튼을 눌러 게임을 시작합니다.")
        .setColor(Color.CYAN)
        .setTimestamp(Instant.now())
        .setAuthor(event.getMember().getNickname(), null, event.getUser().getAvatarUrl())
        .addField("[ 유저 ]", "X", true)
        .addField("[ BOT ]", "X", true);

        Button start = Button.primary("btn:bj_start", "시작하기");
        Button cancel = Button.secondary("btn:bj_cancel", "취소");

        event.replyEmbeds(builder.build()).setComponents(
            ActionRow.of(start, cancel)
        ).queue();
    }

    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        switch (event.getComponentId()) {
            case "btn:bj_start" -> {
            }
            case "btn:bj_cancel" -> {
                event.editMessageEmbeds(
                    new EmbedBuilder()
                    .setDescription("게임을 취소하였습니다.")
                    .setColor(Color.RED)
                    .build()
                ).setComponents().queue();
            }
        }
    }
}
