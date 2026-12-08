package me.mchdf.mcbot.game;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import me.mchdf.mcbot.database.query.DsUser;
import me.mchdf.mcbot.users.UserData;
import me.mchdf.mcbot.users.UserDataManager;
import me.mchdf.mcbot.xp.XPManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.awt.*;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

public class Dice extends ListenerAdapter {

    public static ObjectList<String> coolDown = new ObjectArrayList<>();

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("dice")) {
            return;
        }

        if (coolDown.contains(event.getUser().getId())) {
            event.reply("아직 쿨타임 중이에요! (10초)").setEphemeral(true).queue();
            return;
        }

        if (!UserDataManager.getData().contains(event.getUser())) {
            UserDataManager.getData().addUser(event.getUser());
            DsUser.initNewUser(event.getUser());
        }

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
                if (!event.getMessage().getInteraction().getUser().getId().equals(event.getUser().getId())) {
                    event.reply("다른 유저의 게임입니다. 새로운 게임을 요청하거나, 진행중인 게임을 완료해주세요.").setEphemeral(true).queue();
                    return;
                }
                try {
                    int userResult = SecureRandom.getInstanceStrong().nextInt(1,6);
                    int botResult = SecureRandom.getInstanceStrong().nextInt(1,6);
                    UserData data = UserDataManager.getData().fromUser(event.getUser());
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
                    event.editMessageEmbeds(builder.build()).setComponents().queue();
                    setCoolDown(event);
                } catch (NoSuchAlgorithmException e) {
                    throw new RuntimeException(e);
                }
            }
            case "btn:dice_cancel" -> {
                MessageEmbed embed = new EmbedBuilder()
                        .setDescription("게임을 취소하였습니다.")
                        .setColor(Color.RED)
                        .build();
                event.editMessageEmbeds(embed).setComponents().queue();
            }
        }
    }

    public void setCoolDown(ButtonInteractionEvent event) {
        coolDown.add(event.getUser().getId());
        setTimeout(() -> coolDown.remove(event.getUser().getId()), 10000);
    }

    public static void setTimeout(Runnable runnable, int delay) {
        new Thread(() -> {
            try {
                Thread.sleep(delay);
                runnable.run();
            } catch (Exception e) {
                System.err.println(e);
            }
        }).start();
    }
}
