package me.mchdf.mcbot.commands;

import me.mchdf.mcbot.users.UserData;
import me.mchdf.mcbot.xp.XPManager;
import net.dv8tion.jda.api.OnlineStatus;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.utils.FileUpload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class XP extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(XP.class);
    private static final String CARD_FAILED = "XP 카드를 만들지 못했습니다. 잠시 후 다시 시도해주세요.";

    /** 카드 생성(아바타 다운로드 · DB 조회 · 렌더링)이 다른 이벤트 처리를 막지 않도록 따로 돌린다. */
    private static final ExecutorService CARD_EXECUTOR = Executors.newFixedThreadPool(2, runnable -> {
        Thread thread = new Thread(runnable, "xp-card");
        thread.setDaemon(true);
        return thread;
    });

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("xp")) {
            return;
        }

        switch (event.getOption("option").getAsString()) {
            case "xp_ranking" -> showRanking(event);
            case "xp_card" -> showCard(event);
            default -> event.reply("알 수 없는 옵션입니다.").setEphemeral(true).queue();
        }
    }

    public static void showRanking(SlashCommandInteractionEvent event) {
        MessageEmbed ranking = XPManager.getMCXPRanking();
        if (ranking == null) {
            event.reply("랭킹을 불러오지 못했습니다. 잠시 후 다시 시도해주세요.").setEphemeral(true).queue();
            return;
        }
        event.replyEmbeds(ranking).queue();
    }

    private static void showCard(SlashCommandInteractionEvent event) {
        // DM에서는 멤버가 없으므로 상태를 알 수 없음으로 표시한다.
        Member member = event.getMember();
        OnlineStatus status = member != null ? member.getOnlineStatus() : OnlineStatus.UNKNOWN;

        // 유저 데이터는 이벤트 스레드에서만 다루므로 여기서 값을 읽어 넘긴다.
        User user = event.getUser();
        UserData data = XPManager.userData(user);
        int level = data.getLevel();
        int xp = data.getXP();

        // 아바타 다운로드와 이미지 생성이 3초를 넘길 수 있어 먼저 응답을 예약한다.
        event.deferReply().queue();
        CompletableFuture
                .supplyAsync(() -> XPManager.renderRankCard(user, level, xp, status), CARD_EXECUTOR)
                .orTimeout(20, TimeUnit.SECONDS)
                .whenComplete((card, error) -> {
                    if (error != null) {
                        LOGGER.error("XP 카드 생성 실패: user={}", user.getId(), error);
                    }
                    if (error != null || card == null) {
                        event.getHook().sendMessage(CARD_FAILED).queue();
                        return;
                    }
                    event.getHook().sendFiles(FileUpload.fromData(card, "xp_rank_" + user.getId() + ".png")).queue();
                });
    }
}
