package me.mchdf.mcbot.game;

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
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class RussianRoulette extends ListenerAdapter {

    private static final String SAFE = "😮‍💨";
    private static final String HIT = "🐳";
    private static final List<String> ROULETTE = List.of(SAFE, SAFE, HIT, SAFE, SAFE, SAFE);

    /** 마지막 조작 후 이 시간이 지나면 버려진 게임으로 보고 새 게임을 허용한다. */
    private static final long GAME_TIMEOUT_MILLIS = 10 * 60 * 1000L;
    private static final String NOT_OWNER_MESSAGE = "다른 유저의 게임입니다. 새로운 게임을 요청하거나, 진행중인 게임을 완료해주세요.";

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Cooldown COOLDOWN = new Cooldown(30_000);

    /** 유저 한 명이 진행 중인 게임 한 판 */
    private static final class Game {
        /** 이 게임을 만든 /roulette 인터랙션. 게임 메시지의 버튼이 이 게임의 것인지 가려낸다. */
        final String interactionId;
        long lastActionAt = System.currentTimeMillis();
        final List<String> roulette = new ArrayList<>(ROULETTE);
        final List<String> userShots = new ArrayList<>();
        final List<String> botShots = new ArrayList<>();
        int xp;

        Game(String interactionId) {
            this.interactionId = interactionId;
        }

        boolean expired() {
            return System.currentTimeMillis() - lastActionAt > GAME_TIMEOUT_MILLIS;
        }

        /** 버튼이 눌린 메시지가 이 게임의 메시지인지 (예전 게임의 메시지가 새 게임을 조작하지 못하게 한다) */
        boolean matches(String interactionId) {
            return this.interactionId.equals(interactionId);
        }
    }

    private static final Map<String, Game> GAMES = new ConcurrentHashMap<>();

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("roulette")) {
            return;
        }

        User user = event.getUser();
        XPManager.userData(user);

        if (COOLDOWN.isActive(user.getId())) {
            event.reply("미니게임 쿨다운 중입니다. (30초)").setEphemeral(true).queue();
            return;
        }

        Game current = GAMES.get(user.getId());
        if (current != null && !current.expired()) {
            event.reply("현재 진행중인 게임이 존재합니다. 해당 게임을 먼저 완료해주세요").setEphemeral(true).queue();
            return;
        }
        GAMES.put(user.getId(), new Game(event.getId()));

        EmbedBuilder builder = new EmbedBuilder();
        builder
                .setTitle("🔫 Russian roulette 🔫")
                .setDescription("게임을 시작해주세요!")
                .setColor(Color.CYAN)
                .setAuthor(user.getName(), null, user.getAvatarUrl())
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
        String componentId = event.getComponentId();
        if (!componentId.equals("btn:roulette_start") && !componentId.equals("btn:roulette_shoot") && !componentId.equals("btn:roulette_cancel")) {
            return;
        }
        if (!Dice.isOwner(event)) {
            event.reply(NOT_OWNER_MESSAGE).setEphemeral(true).queue();
            return;
        }

        User user = event.getUser();
        Game game = GAMES.get(user.getId());
        // isOwner가 통과했으므로 getInteractionMetadata()는 null이 아니다.
        boolean active = game != null && game.matches(event.getMessage().getInteractionMetadata().getId());

        if (componentId.equals("btn:roulette_cancel")) {
            if (active) {
                GAMES.remove(user.getId());
            }
            event.editMessageEmbeds(
                    new EmbedBuilder()
                            .setDescription("게임을 취소하였습니다.")
                            .setColor(Color.RED)
                            .build()
            ).setComponents().queue();
            return;
        }

        // 봇 재시작이나 시간 초과, 새 게임 시작으로 이 메시지의 게임이 더 이상 없는 경우
        if (!active) {
            event.editMessageEmbeds(
                    new EmbedBuilder()
                            .setDescription("만료된 게임입니다. 새로운 게임을 시작해주세요.")
                            .setColor(Color.RED)
                            .build()
            ).setComponents().queue();
            return;
        }
        game.lastActionAt = System.currentTimeMillis();

        if (componentId.equals("btn:roulette_start")) {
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
            return;
        }

        // btn:roulette_shoot — 유저가 먼저 쏘고, 살아남으면 봇이 쏜다.
        String userShot = game.roulette.remove(RANDOM.nextInt(game.roulette.size()));
        game.userShots.add(userShot);
        if (userShot.equals(HIT)) {
            gameOver(event, game);
            return;
        }
        game.xp += 50;

        String botShot = game.roulette.remove(RANDOM.nextInt(game.roulette.size()));
        game.botShots.add(botShot);
        if (botShot.equals(HIT)) {
            gameOver(event, game);
            return;
        }

        event.editMessageEmbeds(
                new EmbedBuilder()
                        .setTitle("🔫 Russian roulette 🔫")
                        .setDescription("물총을 발사해주세요! `" + game.xp + "XP`")
                        .setColor(Color.YELLOW)
                        .setAuthor(user.getName(), null, user.getAvatarUrl())
                        .addField("[ 유저 ]", game.userShots.toString(), true)
                        .addField("[ BOT ]", shotsText(game.botShots), true)
                        .build()
        ).queue();
    }

    private static void gameOver(ButtonInteractionEvent event, Game game) {
        User user = event.getUser();
        GAMES.remove(user.getId());
        XPManager.userData(user).addXP(game.xp);
        XPManager.checkLevelUP(user.getId());
        COOLDOWN.start(user.getId());
        event.editMessageEmbeds(
                new EmbedBuilder()
                        .setTitle("🔫 Russian roulette 🔫")
                        .setDescription("게임이 종료되었습니다! `+" + game.xp + "XP`")
                        .setColor(Color.GREEN)
                        .setAuthor(user.getName(), null, user.getAvatarUrl())
                        .addField("[ 유저 ]", game.userShots.toString(), true)
                        .addField("[ BOT ]", shotsText(game.botShots), true)
                        .build()
        ).setComponents().queue();
    }

    /** 유저가 첫 발에 맞으면 봇은 쏘지 않으므로 빈 목록일 수 있다. */
    private static String shotsText(List<String> shots) {
        return shots.isEmpty() ? "X" : shots.toString();
    }
}
