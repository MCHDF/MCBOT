package me.mchdf.mcbot.economy;

import me.mchdf.mcbot.utils.Config;
import me.mchdf.mcbot.user.UserData;
import me.mchdf.mcbot.user.UserDataManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.*;
import java.text.NumberFormat;
import java.time.Instant;
import java.util.Locale;

public class Economy extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(Economy.class);

    @Override
    public void onMessageReceived(MessageReceivedEvent event) {
        if (!event.isFromGuild() || event.isWebhookMessage() || event.isFromThread() || !event.getAuthor().getId().equals(Config.OWNER_ID)) {
            return;
        }

        switch (event.getMessage().getContentDisplay()) {
            case "!eco":
                sendEconomyHelp(event);
                break;
            case "!돈":
                showEconomyMoney(event);
                break;
            case "!랭킹":
                break;
            case "!일일보상":
                break;
            case "!경제가입":
                registerEconomy(event);
                break;
            case "!경제탈퇴":
                break;
        }
    }

    public void sendEconomyHelp(MessageReceivedEvent event) {
        MessageEmbed embed = new EmbedBuilder()
                .setTitle("Economy")
                .setDescription("간단히 즐길 수 있는 경제 시스템 명령어를 알려드릴게요!")
                .addField("돈", "```유저분의 현재 잔액을 표시해드려요!```", true)
                .addField("랭킹", "```경제 시스템 전체 랭킹을 보여드려요!", true)
                .addField("일일보상", "```매일 일일보상을 획득하실 수 있어요!```", true)
                .addField("경제가입", "```경제 시스템을 가입하기 위한 절차를 안내해드릴게요!```", true)
                .addField("경제탈퇴", "```경제 시스템 탈퇴를 위한 절차를 안내해드릴게요!", true)
                .setColor(Color.YELLOW)
                .setTimestamp(Instant.now())
                .setFooter("Powered By MCBOT")
                .build();
        event.getChannel().sendMessageEmbeds(embed).queue();
    }

    public void showEconomyMoney(MessageReceivedEvent event) {
        EmbedBuilder embed = new EmbedBuilder();
        embed.setAuthor(event.getAuthor().getName(), event.getAuthor().getAvatarUrl(), event.getAuthor().getAvatarUrl());
        UserData data = UserDataManager.getData().getUserData(event.getAuthor());
        long money = data.getMoney();
        embed.addField("[ 잔액 ]", NumberFormat.getInstance(Locale.KOREA).format(money), true);
        event.getChannel().sendMessageEmbeds(embed.build()).queue();
    }

    public void registerEconomy(MessageReceivedEvent event) {
        UserData data = UserDataManager.getData().getUserData(event.getAuthor());
        if (data == null) {
            data = new UserData(event.getAuthor());
            data.setAllowEconomy();
            data.setMoney(100000);
            data.setName(event.getAuthor().getName());
            UserDataManager.getData().addUser(event.getAuthor(), data);
            LOGGER.info("New User has register MCBOT Economy! (" + event.getAuthor().getId() + ")");
            event.getChannel().sendMessage("유저 객체 가입 완료").queue();
        }
    }
}
