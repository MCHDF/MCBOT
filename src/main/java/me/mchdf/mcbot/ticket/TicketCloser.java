package me.mchdf.mcbot.ticket;

import java.util.concurrent.TimeUnit;

import me.mchdf.mcbot.database.query.Ticket;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** "티켓 닫기" 버튼 처리 */
final class TicketCloser {

    private static final Logger LOGGER = LoggerFactory.getLogger(TicketCloser.class);

    private TicketCloser() {
    }

    static void close(ButtonInteractionEvent event) {
        Member member = event.getMember();
        if (member == null || event.getChannelType() != ChannelType.TEXT || !member.hasPermission(Permission.MODERATE_MEMBERS)) {
            event.reply("사용할 수 없습니다.").setEphemeral(true).queue();
            return;
        }
        event.deferReply(true).queue();
        TicketThreads.submit("티켓 닫기 (channel " + event.getChannel().getId() + ")",
                () -> closeNow(event, member, event.getChannel().asTextChannel()));
    }

    private static void closeNow(ButtonInteractionEvent event, Member member, TextChannel channel) {
        if (!Ticket.isTicket(channel)) {
            answer(event, "티켓 기록을 찾지 못했습니다. 다시 시도해도 같으면 채널을 직접 삭제해 주세요.");
            return;
        }
        String threadId = Ticket.getThreadIdByChannelId(channel.getId());

        // 채널을 먼저 지운다. 기록을 먼저 지우면 채널 삭제에 실패했을 때 닫기 버튼을 다시 쓸 수 없다.
        try {
            channel.delete().timeout(TicketThreads.REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS).complete();
        } catch (RuntimeException e) {
            LOGGER.error("티켓 채널을 지우지 못함: {}", channel.getId(), e);
            answer(event, "티켓 채널을 지우지 못했습니다. 잠시 후에 다시 시도해 주세요.");
            return;
        }
        Ticket.deleteTicketByChannelId(channel.getId());
        LOGGER.info("'{}' 님이 '{}' 티켓을 닫음", member.getUser().getName(), channel.getName());

        if (threadId != null) {
            finishThread(event, member, threadId);
        }
    }

    /** 종료 문구를 남긴 뒤 보관한다. 글을 보내면 보관이 풀리므로 순서를 지켜야 한다. */
    private static void finishThread(ButtonInteractionEvent event, Member member, String threadId) {
        ThreadChannel thread = TicketThreads.open(event.getGuild(), threadId);
        if (thread == null) {
            LOGGER.warn("티켓 기록 스레드가 없어 종료 문구를 남기지 못함: {}", threadId);
            return;
        }
        try {
            TicketThreads.send(thread, closeMessage(member.getNickname(), member.getUser().getName()));
        } catch (RuntimeException e) {
            LOGGER.error("티켓 종료 문구를 남기지 못함: {}", threadId, e);
        }
        thread.getManager().setArchived(true)
                .timeout(TicketThreads.REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS).complete();
    }

    static String closeMessage(String nickname, String userName) {
        String name = nickname != null ? nickname + "(" + userName + ")" : userName;
        return "**운영진 " + name + "님이 티켓을 닫았습니다.**";
    }

    private static void answer(ButtonInteractionEvent event, String text) {
        // 버튼을 연달아 눌렀다면 채널이 이미 사라져 답을 보낼 수 없을 수 있다.
        event.getHook().editOriginal(text).queue(null,
                error -> LOGGER.debug("티켓 닫기 결과를 알리지 못함", error));
    }
}
