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

public class RSP extends ListenerAdapter {

    public static final ObjectList<String> rpsArr = ObjectArrayList.of("✌️", "🖐️", "✊");
    public static final Button rock = Button.primary("btn:rock", "바위").withEmoji(Emoji.fromUnicode("✊"));
    public static final Button scissor = Button.primary("btn:scissor", "가위").withEmoji(Emoji.fromUnicode("✌️"));
    public static final Button paper = Button.primary("btn:paper", "보").withEmoji(Emoji.fromUnicode("🖐️"));
    public static ObjectList<String> coolDown = new ObjectArrayList<>();

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("rps")) {
            return;
        }

        if (!UserDataManager.getData().contains(event.getUser())) {
            UserDataManager.getData().addUser(event.getUser());
            DsUser.initNewUser(event.getUser());
        }

        if (coolDown.contains(event.getUser().getId())) {
            event.reply("아직 쿨타임 중이에요! (10초)").setEphemeral(true).queue();
            return;
        }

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
        switch (event.getComponentId()) {
            case "btn:rock", "btn:scissor", "btn:paper" -> {

                if (!event.getMessage().getInteraction().getUser().getId().equals(event.getUser().getId())) {
                    event.reply("다른 유저의 게임입니다. 새로운 게임을 요청하거나, 진행중인 게임을 완료해주세요.").setEphemeral(true).queue();
                    return;
                }

                UserData data = UserDataManager.getData().fromUser(event.getUser());
                String botChoice = rpsArr.get((int) Math.floor(Math.random() * rpsArr.size()));
                String userChoice = event.getComponentId().equals("btn:rock") ? "✊" : event.getComponentId().equals("btn:scissor") ? "✌️" : "🖐️";
                final MessageEmbed.Field USER_CHOICE_FIELD = new MessageEmbed.Field("[ 유저 ]", userChoice, true);
                final MessageEmbed.Field BOT_CHOICE_FIELD = new MessageEmbed.Field("[ MCBOT ]", botChoice, true);
                final String USER_AVATAR_URL = event.getUser().getAvatarUrl();
                final String USER_NAME = event.getUser().getName();
                if (
                    (event.getComponentId().equals("btn:rock") && botChoice.equals("✌️")) || 
                    (event.getComponentId().equals("btn:scissor") && botChoice.equals("🖐️")) || 
                    (event.getComponentId().equals("btn:paper") && botChoice.equals("✊"))
                ) {
                    event.editMessageEmbeds(
                            new EmbedBuilder()
                                    .setTitle("Victory!")
                                    .setDescription("승리하셨습니다!")
                                    .setColor(Color.CYAN)
                                    .setAuthor(USER_NAME, null, event.getUser().getAvatarUrl())
                                    .addField(USER_CHOICE_FIELD)
                                    .addField(BOT_CHOICE_FIELD)
                                    .build()
                    ).setComponents().queue();
                    data.addXP(50);
                } else if (userChoice.equals(botChoice)) {
                    event.editMessageEmbeds(
                            new EmbedBuilder()
                                    .setTitle("DRAW!")
                                    .setDescription("무승부!")
                                    .setColor(Color.decode("#377636"))
                                    .setAuthor(USER_NAME, null, USER_AVATAR_URL)
                                    .addField(USER_CHOICE_FIELD)
                                    .addField(BOT_CHOICE_FIELD)
                                    .build()
                    ).setComponents().queue();
                    data.addXP(25);
                } else {
                    event.editMessageEmbeds(
                            new EmbedBuilder()
                                    .setTitle("Defeat!")
                                    .setDescription("패배하였습니다!")
                                    .setColor(Color.RED)
                                    .setAuthor(USER_NAME, null, USER_AVATAR_URL)
                                    .addField(USER_CHOICE_FIELD)
                                    .addField(BOT_CHOICE_FIELD)
                                    .build()
                    ).setComponents().queue();
                }

                XPManager.checkLevelUP(event.getUser().getId());
                setCoolDown(event);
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
