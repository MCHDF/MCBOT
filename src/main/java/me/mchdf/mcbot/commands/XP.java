package me.mchdf.mcbot.commands;

import me.mchdf.mcbot.xp.XPManager;
import net.dv8tion.jda.api.OnlineStatus;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.utils.FileUpload;

public class XP extends ListenerAdapter {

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

        // 아바타 다운로드와 이미지 생성이 3초를 넘길 수 있어 먼저 응답을 예약한다.
        event.deferReply().queue();
        byte[] card = XPManager.renderRankCard(event.getUser(), status);
        if (card == null) {
            event.getHook().sendMessage("XP 카드를 만들지 못했습니다. 잠시 후 다시 시도해주세요.").queue();
            return;
        }
        event.getHook().sendFiles(FileUpload.fromData(card, "xp_rank_" + event.getUser().getId() + ".png")).queue();
    }
}
