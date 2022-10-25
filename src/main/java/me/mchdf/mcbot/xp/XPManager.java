package me.mchdf.mcbot.xp;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.URL;
import java.time.Instant;
import java.util.concurrent.ThreadLocalRandom;

import javax.annotation.Nonnull;
import javax.imageio.ImageIO;

import me.mchdf.mcbot.user.UserData;
import me.mchdf.mcbot.user.UserDataManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import org.jetbrains.annotations.NotNull;

public class XPManager {

    private static final int RPS_XP = 30;

    static Button cancel = Button.secondary("mc_service_cancel", "조금만 더 생각해볼게요...").withEmoji(Emoji.fromUnicode("🤔"));
    static Button exit = Button.secondary("all_done", "완료된 작업").withDisabled(true);
    static String contact = "Contact - MCHDF#9999";

    public static void addMessageXP(User user) {
        UserData data = UserDataManager.getData().getUserData(user);
        int MESSAGE_XP = ThreadLocalRandom.current().nextInt(1, 5) + 1;
        data.addXP(MESSAGE_XP);
        if (data.getXP() >= (data.getLevel() * 300)) {
            data.setXP(data.getXP() - (data.getLevel() * 300));
            System.out.println(data.getName() + " Level UP! (" + data.getLevel() + " -> " + (data.getLevel() + 1) + ")");
            data.addLevel();
        }
    }

    public static void addRPSWinXP(User user) {
        UserDataManager.getData().getUserData(user).addXP(RPS_XP);
        UserData data = UserDataManager.getData().getUserData(user);
        if (data.getXP() >= (data.getLevel() * 300)) {
            data.setXP(data.getXP() - (data.getLevel() * 300));
            data.addLevel();
        }
    }

    public static int getUserXP(User user) {
        return UserDataManager.getData().getUserData(user).getXP();
    }

    public static int getUserLevel(User user) {
        return UserDataManager.getData().getUserData(user).getLevel();
    }

    public static void setAllowXPService(User user) {
        UserDataManager.getData().getUserData(user).setAllowXP();
    }

    public static void setDenyXPService(User user) {
        UserDataManager.getData().getUserData(user).setDenyXP();
    }

    public static @Nonnull File getXPCard(User user) {
        String path = System.getProperty("user.dir") + "XP_Card.png";

        try {
            BufferedImage image = ImageIO.read(new URL("http://api.mchdf.ga/api/user/" + user.getId()));
            ImageIO.write(image, "png", new File(path));
        } catch (IOException e) {
            e.printStackTrace();
        }
        return new File(path);
    }

    public static void allowXPService(ButtonInteractionEvent event) {
        final User user = event.getUser();
        Button agree = Button.success("xp_agree_confirm", "동의하고 서비스를 이용할게요!").withEmoji(Emoji.fromUnicode("😀"));
        MessageEmbed embed = new EmbedBuilder()
        .setTitle("MCBOT XP Service")
        .setThumbnail(user.getAvatarUrl())
        .setColor(Color.YELLOW)
        .setTimestamp(Instant.now())
        .setAuthor(user.getName())
        .setDescription("MCBOT의 XP 서비스는 아래의 정보 수집을 동의해야 이용이 가능합니다.")
        .addField("[ 정보 수집 ]", " - 유저 고유 아이디\n - 유저 닉네임", false)
        .setFooter(contact)
        .build();
        event.editMessageEmbeds(embed).setActionRow(
                agree, cancel
        ).queue();
    }

    public static void allowXPServiceConfirm(ButtonInteractionEvent event) {
        final User user = event.getUser();
        MessageEmbed embed = new EmbedBuilder()
        .setTitle("MCBOT XP Service")
        .setThumbnail(user.getAvatarUrl())
        .setColor(Color.GREEN)
        .setTimestamp(Instant.now())
        .setAuthor(user.getName())
        .setDescription("MCBOT XP 서비스를 가입해주셔서 감사합니다!\n앞으로도 자주 봐요!")
        .setFooter(contact)
        .build();
        event.editMessageEmbeds(embed).setActionRow(
                exit
        ).queue();
        setAllowXPService(user);
    }

    // 기존 정보를 저장할지, 삭제할지 고르는 메뉴도 필요할듯
    public static void denyXPService(ButtonInteractionEvent event) {
        final User user = event.getUser();
        Button deny = Button.danger("xp_deny_confirm", "서비스 이용을 중단할게요!").withEmoji(Emoji.fromUnicode("❌"));
        MessageEmbed embed = new EmbedBuilder()
        .setTitle("MCBOT XP Service")
        .setDescription("정말 XP 서비스 이용을 중단하시는건가요?")
        .setThumbnail(user.getAvatarUrl())
        .setColor(Color.YELLOW)
        .setTimestamp(Instant.now())
        .setAuthor(user.getName())
        .setFooter("(서비스 이용을 중단하면 개인정보 수집을 중단합니다. 다만, Economy 서비스를 이용하고있다면 서비스 이용을 유지하기 위해 개인정보 수집이 계속됩니다.)\n"+contact)
        .build();
        event.editMessageEmbeds(embed).setActionRow(
                deny, cancel
        ).queue();
    }

    public static void denyXPServiceConfirm(ButtonInteractionEvent event) {
        final User user = event.getUser();
        UserData data = UserDataManager.getData().getUserData(user);
        data.setDenyXP();
        MessageEmbed embed = new EmbedBuilder()
                .setTitle("MCBOT XP Service")
                .setDescription("MCBOT XP 서비스 이용이 중단되었습니다. 언제든 돌아와주세요!")
                .setThumbnail(user.getAvatarUrl())
                .setColor(Color.RED)
                .setTimestamp(Instant.now())
                .setAuthor(user.getName())
                .setFooter(contact)
                .build();
        event.editMessageEmbeds(embed).setActionRow(
                exit
        ).queue();
        setDenyXPService(user);
    }
}
