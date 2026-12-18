package me.mchdf.mcbot.game;

import me.mchdf.mcbot.users.UserData;
import me.mchdf.mcbot.xp.XPManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.awt.*;
import java.security.SecureRandom;
import java.util.List;

public class RSP extends ListenerAdapter {

    private static final String ROCK = "✊";
    private static final String SCISSOR = "✌️";
    private static final String PAPER = "🖐️";
    private static final List<String> CHOICES = List.of(SCISSOR, PAPER, ROCK);
    private static final String COOLDOWN_MESSAGE = "아직 쿨타임 중이에요! (10초)";

    public static final Button rock = Button.primary("btn:rock", "바위").withEmoji(Emoji.fromUnicode(ROCK));
    public static final Button scissor = Button.primary("btn:scissor", "가위").withEmoji(Emoji.fromUnicode(SCISSOR));
    public static final Button paper = Button.primary("btn:paper", "보").withEmoji(Emoji.fromUnicode(PAPER));

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Cooldown COOLDOWN = new Cooldown(10_000);

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("rps")) {
            return;
        }

        if (COOLDOWN.isActive(event.getUser().getId())) {
            event.reply(COOLDOWN_MESSAGE).setEphemeral(true).queue();
            return;
        }

        XPManager.userData(event.getUser());

        EmbedBuilder builder = new EmbedBuilder();
        builder
                .setTitle("Rock Scissor Paper!")
                .setColor(Color.ORANGE)
                .setAuthor(event.getUser().getName(), null, event.getUser().getAvatarUrl())
                .addField("[ 선택하세요! ]", "✊✌️🖐️", true)
                .addField("[ MCBOT ]", "✊✌️🖐️", true);
        event.replyEmbeds(builder.build()).setComponents(ActionRow.of(rock, scissor, paper)).queue();
    }

    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        String userChoice = switch (event.getComponentId()) {
            case "btn:rock" -> ROCK;
            case "btn:scissor" -> SCISSOR;
            case "btn:paper" -> PAPER;
            default -> null;
        };
        if (userChoice == null) {
            return;
        }

        if (!Dice.isOwner(event)) {
            event.reply("다른 유저의 게임입니다. 새로운 게임을 요청하거나, 진행중인 게임을 완료해주세요.").setEphemeral(true).queue();
            return;
        }
        // 게임 메시지를 여러 개 띄워 두고 연달아 누르는 것을 막는다.
        if (COOLDOWN.isActive(event.getUser().getId())) {
            event.reply(COOLDOWN_MESSAGE).setEphemeral(true).queue();
            return;
        }

        UserData data = XPManager.userData(event.getUser());
        String botChoice = CHOICES.get(RANDOM.nextInt(CHOICES.size()));
        EmbedBuilder builder = new EmbedBuilder()
                .setAuthor(event.getUser().getName(), null, event.getUser().getAvatarUrl())
                .addField("[ 유저 ]", userChoice, true)
                .addField("[ MCBOT ]", botChoice, true);

        if (beats(userChoice, botChoice)) {
            builder.setTitle("Victory!").setDescription("승리하셨습니다!").setColor(Color.CYAN);
            data.addXP(50);
        } else if (userChoice.equals(botChoice)) {
            builder.setTitle("DRAW!").setDescription("무승부!").setColor(Color.decode("#377636"));
            data.addXP(25);
        } else {
            builder.setTitle("Defeat!").setDescription("패배하였습니다!").setColor(Color.RED);
        }

        XPManager.checkLevelUP(event.getUser().getId());
        COOLDOWN.start(event.getUser().getId());
        event.editMessageEmbeds(builder.build()).setComponents().queue();
    }

    private static boolean beats(String a, String b) {
        return (a.equals(ROCK) && b.equals(SCISSOR))
                || (a.equals(SCISSOR) && b.equals(PAPER))
                || (a.equals(PAPER) && b.equals(ROCK));
    }
}
