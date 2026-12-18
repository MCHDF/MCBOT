package me.mchdf.mcbot.game;

import me.mchdf.mcbot.users.UserData;
import me.mchdf.mcbot.xp.XPManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.awt.*;
import java.security.SecureRandom;

public class Dice extends ListenerAdapter {

    private static final String COOLDOWN_MESSAGE = "아직 쿨타임 중이에요! (10초)";
    private static final String NOT_OWNER_MESSAGE = "다른 유저의 게임입니다. 새로운 게임을 요청하거나, 진행중인 게임을 완료해주세요.";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Cooldown COOLDOWN = new Cooldown(10_000);

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("dice")) {
            return;
        }

        if (COOLDOWN.isActive(event.getUser().getId())) {
            event.reply(COOLDOWN_MESSAGE).setEphemeral(true).queue();
            return;
        }

        XPManager.userData(event.getUser());

        MessageEmbed embed = new EmbedBuilder()
                .setTitle("🎲 Dice 🎲")
                .setDescription("주사위를 굴려주세요!")
                .addField("[ 유저 ]", "X", true)
                .addField("[ BOT ]", "X", true)
                .setColor(Color.CYAN)
                .setAuthor(event.getUser().getName(), null, event.getUser().getAvatarUrl())
                .build();
        Button start = Button.primary("btn:dice_roll_start", "굴리기").withEmoji(Emoji.fromUnicode("🎲"));
        Button cancel = Button.danger("btn:dice_cancel", "취소").withEmoji(Emoji.fromUnicode("🗑️"));
        event.replyEmbeds(embed).setComponents(ActionRow.of(start, cancel)).queue();
    }

    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        switch (event.getComponentId()) {
            case "btn:dice_roll_start" -> {
                if (!isOwner(event)) {
                    event.reply(NOT_OWNER_MESSAGE).setEphemeral(true).queue();
                    return;
                }
                // 게임 메시지를 여러 개 띄워 두고 연달아 굴리는 것을 막는다.
                if (COOLDOWN.isActive(event.getUser().getId())) {
                    event.reply(COOLDOWN_MESSAGE).setEphemeral(true).queue();
                    return;
                }
                int userResult = RANDOM.nextInt(1, 7);
                int botResult = RANDOM.nextInt(1, 7);
                UserData data = XPManager.userData(event.getUser());
                EmbedBuilder builder = new EmbedBuilder()
                        .addField("[ 유저 ]", String.valueOf(userResult), true)
                        .addField("[ BOT ]", String.valueOf(botResult), true)
                        .setAuthor(event.getUser().getName(), null, event.getUser().getAvatarUrl());

                if (userResult > botResult) {
                    builder
                            .setTitle("🎉 WIN 🎉")
                            .setDescription("승리하셨습니다!\n`+50XP`")
                            .setColor(Color.GREEN);
                    data.addXP(50);
                } else if (userResult < botResult) {
                    builder
                            .setTitle("😭 DEFEAT 😭")
                            .setDescription(" 패배하셨습니다...\n`+0XP`")
                            .setColor(Color.RED);
                } else {
                    builder
                            .setTitle("🤔 DRAW 🤔")
                            .setDescription(" 비겼습니다\n`+25XP`")
                            .setColor(Color.decode("#274e13"));
                    data.addXP(25);
                }
                XPManager.checkLevelUP(event.getUser().getId());
                COOLDOWN.start(event.getUser().getId());
                event.editMessageEmbeds(builder.build()).setComponents().queue();
            }
            case "btn:dice_cancel" -> {
                if (!isOwner(event)) {
                    event.reply(NOT_OWNER_MESSAGE).setEphemeral(true).queue();
                    return;
                }
                MessageEmbed embed = new EmbedBuilder()
                        .setDescription("게임을 취소하였습니다.")
                        .setColor(Color.RED)
                        .build();
                event.editMessageEmbeds(embed).setComponents().queue();
            }
        }
    }

    /** 버튼을 누른 사람이 게임을 시작한 사람인지 확인한다. */
    static boolean isOwner(ButtonInteractionEvent event) {
        Message.InteractionMetadata origin = event.getMessage().getInteractionMetadata();
        return origin != null && origin.getUser().getId().equals(event.getUser().getId());
    }
}
