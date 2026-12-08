package me.mchdf.mcbot.game;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import me.mchdf.mcbot.database.query.DsUser;
import me.mchdf.mcbot.users.UserDataManager;
import me.mchdf.mcbot.xp.XPManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.awt.*;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

public class RussianRoulette extends ListenerAdapter {

    private static final List<String> ROULETTE = new ArrayList<>(Arrays.asList(
            "😮‍💨", "😮‍💨", "🐳", "😮‍💨", "😮‍💨", "😮‍💨"
    ));

    private static HashMap<String, List<String>> userStat = new HashMap<>();
    private static HashMap<String, List<String>> botStat = new HashMap<>();

    private static ObjectList<String> inGame = new ObjectArrayList<>();
    private static HashMap<String, List<String>> gameList = new HashMap<>();
    private static HashMap<String, Integer> accumulate_xp = new HashMap<>();

    public static ObjectList<String> coolDown = new ObjectArrayList<>();

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("roulette")) {
            return;
        }

        User user = event.getUser();
        if (!UserDataManager.getData().contains(event.getUser())) {
            UserDataManager.getData().addUser(event.getUser());
            DsUser.initNewUser(event.getUser());
        }

        if (coolDown.contains(event.getUser().getId())) {
            event.reply("미니게임 쿨다운 중입니다. (30초)").setEphemeral(true).queue();
            return;
        }

        if (inGame.contains(user.getId())) {
            event.reply("현재 진행중인 게임이 존재합니다. 해당 게임을 먼저 완료해주세요").setEphemeral(true).queue();
                return;
        } else {
            inGame.add(user.getId());
        }

        EmbedBuilder builder = new EmbedBuilder();
        builder
                .setTitle("🔫 Russian roulette 🔫")
                .setDescription("게임을 시작해주세요!")
                .setColor(Color.CYAN)
                .setAuthor(event.getUser().getName(), null, event.getUser().getAvatarUrl())
                .addField("[ 유저 ]", "X", true)
                .addField("[ BOT ]", "X", true);
        event.replyEmbeds(builder.build()).setComponents(
                ActionRow.of(
                        Button.primary("btn:roulette_start", "시작하기"),
                        Button.danger("btn:roulette_cancel", "취소")
                )
        ).queue();
        
    }

    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        User user = event.getUser();

        switch (event.getComponentId()) {
            case "btn:roulette_start" -> {
                if (!event.getMessage().getInteraction().getUser().getId().equals(event.getUser().getId())) {
                    event.reply("다른 유저의 게임입니다. 새로운 게임을 요청하거나, 진행중인 게임을 완료해주세요.").setEphemeral(true).queue();
                    return;
                }
            
                accumulate_xp.put(event.getUser().getId(), 0);
                gameList.put(user.getId(), new ArrayList<>(ROULETTE));
                userStat.put(user.getId(), new ArrayList<>());
                botStat.put(user.getId(), new ArrayList<>());
                EmbedBuilder builder = new EmbedBuilder();
                builder
                        .setTitle("🔫 Russian roulette 🔫")
                        .setDescription("물총을 발사해주세요!")
                        .setColor(Color.CYAN)
                        .setAuthor(user.getName(), null, user.getAvatarUrl())
                        .addField("[ 유저 ]", "X", true)
                        .addField("[ BOT ]", "X", true);
                event.editMessageEmbeds(builder.build()).setComponents(
                        ActionRow.of(
                                Button.primary("btn:roulette_shoot", "발사!").withEmoji(Emoji.fromUnicode("🔫"))
                        )
                ).queue();
            }
            case "btn:roulette_shoot" -> {
                if (!event.getMessage().getInteraction().getUser().getId().equals(event.getUser().getId())) {
                    event.reply("다른 유저의 게임입니다. 새로운 게임을 요청하거나, 진행중인 게임을 완료해주세요.").setEphemeral(true).queue();
                    return;
                }
                List<String> roulette = gameList.get(user.getId());
                List<String> userS = userStat.get(user.getId());
                List<String> botS = botStat.get(user.getId());
                int xp = accumulate_xp.get(event.getUser().getId());

                try {
                    int i = SecureRandom.getInstanceStrong().nextInt(1, roulette.size());
                    String s = roulette.get(i);
                    userS.add(s);
                    roulette.remove(i);
                    userStat.put(user.getId(), userS);
                    botStat.put(user.getId(), botS);
                    if (s.equals("🐳")) {
                        // game over
                        gameOver(event, xp);
                        return;
                    } else {
                        xp += 50;
                        accumulate_xp.put(user.getId(), xp);
                    }
                } catch (NoSuchAlgorithmException e) {
                    throw new RuntimeException(e);
                }
                try {
                    int i = SecureRandom.getInstanceStrong().nextInt(1, roulette.size());
                    String s = roulette.get(i);
                    botS.add(s);
                    roulette.remove(i);
                    userStat.put(user.getId(), userS);
                    botStat.put(user.getId(), botS);
                    if (s.equals("🐳")) {
                        // game over
                        gameOver(event, xp);
                        return;
                    }
                } catch (NoSuchAlgorithmException e) {
                    throw new RuntimeException(e);
                }

                event.editMessageEmbeds(
                        new EmbedBuilder()
                                .setTitle("🔫 Russian roulette 🔫")
                                .setDescription("물총을 발사해주세요! `" + xp + "XP`")
                                .setColor(Color.YELLOW)
                                .setAuthor(user.getName(), null, user.getAvatarUrl())
                                .addField("[ 유저 ]", userS.toString(), true)
                                .addField("[ BOT ]", botS.toString(), true)
                                .build()
                ).queue();
            }
            case "btn:roulette_cancel" -> {
                if (!event.getMessage().getInteraction().getUser().getId().equals(event.getUser().getId())) {
                    event.reply("다른 유저의 게임입니다. 새로운 게임을 요청하거나, 진행중인 게임을 완료해주세요.").setEphemeral(true).queue();
                    return;
                }
                event.editMessageEmbeds(
                        new EmbedBuilder()
                                .setDescription("게임을 취소하였습니다.")
                                .setColor(Color.RED)
                                .build()
                ).setComponents().queue();
                inGame.remove(event.getUser().getId());
            }
        }
    }

    public void gameOver(ButtonInteractionEvent event, int xp) {
        UserDataManager.getData().fromUser(event.getUser()).addXP(xp);
        XPManager.checkLevelUP(event.getUser().getId());
        event.editMessageEmbeds(
                new EmbedBuilder()
                        .setTitle("🔫 Russian roulette 🔫")
                        .setDescription("게임이 종료되었습니다! `+" + xp + "XP`")
                        .setColor(Color.GREEN)
                        .setAuthor(event.getUser().getName(), null, event.getUser().getAvatarUrl())
                        .addField("[ 유저 ]", userStat.get(event.getUser().getId()).toString(), true)
                        .addField("[ BOT ]", botStat.get(event.getUser().getId()).toString(), true)
                        .build()
        ).setComponents().queue();
        setCoolDown(event.getUser());
        userStat.remove(event.getUser().getId());
        botStat.remove(event.getUser().getId());
        gameList.remove(event.getUser().getId());
        accumulate_xp.remove(event.getUser().getId());
        inGame.remove(event.getUser().getId());
    }

    public void setCoolDown(User user) {
        coolDown.add(user.getId());
        setTimeout(() -> coolDown.remove(user.getId()), 30000);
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
