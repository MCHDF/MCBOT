package me.mchdf.mcbot.ticket;

import java.awt.Color;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.Date;
import java.util.EnumSet;

import me.mchdf.mcbot.database.query.Ticket;
import me.mchdf.mcbot.utils.Config;
import me.mchdf.mcbot.utils.TicketType;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.concrete.Category;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.entities.channel.middleman.MessageChannel;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.buttons.Button;

import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TicketManagement extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(TicketManagement.class);
    private static Button closeBtn;

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.isFromGuild()) {
            return;
        }

        MessageChannel channel = event.getChannel();

        // 티켓 서비스 시작 명령어
        if (event.getName().equals("ticket-start")) {
            if (event.getMember().hasPermission(Permission.MODERATE_MEMBERS) || event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
                EmbedBuilder builder = new EmbedBuilder()
                        .setTitle("CounterOnline Ticket Support")
                        .setColor(Color.GREEN)
                        .setDescription("""
                                디스코드 티켓 문의 채널에 오신것을 환영합니다!
                                티켓 서비스는 플레이어분의 문의를 다른 문의와 섞이지 않게 하여 좀 더 정확하고 빠른 확인 및 답변을 제공하고 있습니다.
                                서비스를 이용하시기 전에, 아래의 유의 사항을 확인 하시기 바랍니다!""")
                        .addField("[ 유의사항 ]", """
                                 - 서버와 관련되지 않는 문의를 하거나 서비스를 오남용 하는 경우, 게임정지 및 디스코드 인증 회수 처리합니다.
                                 - 정지 해제를 위한 소명문 제출은 `이용 정지 소명`을 이용해주시기 바랍니다.
                                 - 채팅 정지로 인한 문제는 `채팅 정지 문의`를 이용해주시기 바랍니다.\
                                """, false)
                        .addField("[ 📩 ]", "일반 문의", true)
                        .addField("[ 📝 ]", "이용 정지 소명", true)
                        .addField("[ 😶 ]", "채팅 정지 문의", true)
                        .setFooter("Powered By MCBOT");
                channel.sendMessageEmbeds(builder.build())
                        .setActionRow(
                                Button.primary("btn:manage:ticket-support", "일반 문의").withEmoji(Emoji.fromUnicode("📩")),
                                Button.primary("btn:manage:ticket-hansei", "이용 정지 소명").withEmoji(Emoji.fromUnicode("📝")),
                                Button.primary("btn:manage:ticket-chat", "채팅 정지 문의").withEmoji(Emoji.fromUnicode("😶")))
                        .queue();
                event.reply("티켓 안내문 생성이 완료되었습니다.").setEphemeral(true).queue();
            }
        }
    }

    @Override
    public void onButtonInteraction(@NotNull ButtonInteractionEvent event) {
        String button = event.getComponentId();
        closeBtn = Button.secondary("btn:manage:ticket-close", "티켓 닫기").withEmoji(Emoji.fromUnicode("🔒"));
        MessageEmbed checker = new EmbedBuilder()
                .setTitle("티켓 사용 확인")
                .setDescription("정말 티켓을 생성하시겠습니까?")
                .setColor(Color.YELLOW)
                .setTimestamp(Instant.now())
                .build();
        Button ticketNo = Button.danger("btn:ticket_create_no", "아니오").withEmoji(Emoji.fromUnicode("❎"));

        switch (button) {
            case "btn:manage:ticket-support" -> event.replyEmbeds(checker).addActionRow(
                            Button.success("btn:normal_ticket_yes", "네").withEmoji(Emoji.fromUnicode("✅")),
                            ticketNo)
                    .setEphemeral(true)
                    .queue();
            case "btn:manage:ticket-hansei" -> event.replyEmbeds(checker).addActionRow(
                            Button.success("btn:hansei_ticket_yes", "네").withEmoji(Emoji.fromUnicode("✅")),
                            ticketNo)
                    .setEphemeral(true)
                    .queue();
            case "btn:manage:ticket-chat" -> event.replyEmbeds(checker).addActionRow(
                            Button.success("btn:chat_ticket_yes", "네").withEmoji(Emoji.fromUnicode("✅")),
                            ticketNo)
                    .setEphemeral(true)
                    .queue();
            case "btn:manage:ticket-close" -> Ticket.closeByButton(event);
            default -> {
            }
        }
    }

    public static ThreadChannel createTicketThread(ButtonInteractionEvent event, String threadName) {
        TextChannel thCh = event.getGuild().getTextChannelById("934571351749054494");
        return switch (event.getGuild().getBoostTier()) {
            case TIER_1 ->
                    thCh.createThreadChannel(threadName).setAutoArchiveDuration(ThreadChannel.AutoArchiveDuration.TIME_3_DAYS).complete();
            case TIER_2, TIER_3 ->
                    thCh.createThreadChannel(threadName).setAutoArchiveDuration(ThreadChannel.AutoArchiveDuration.TIME_1_WEEK).complete();
            default ->
                    thCh.createThreadChannel(threadName).setAutoArchiveDuration(ThreadChannel.AutoArchiveDuration.TIME_24_HOURS).complete();
        };
    }

    public static TextChannel createTicketChannel(ButtonInteractionEvent event, TicketType type) {
        String name = switch (type) {
            case SUPPORT -> "문의-" + event.getUser().getName();
            case HANSEI -> "이용 정지 소명-" + event.getUser().getName();
            case GAME_CHAT -> "Chat-" + event.getUser().getName();
        };

        Category category = event.getGuild().getCategoryById("848908054569418782");

        return event.getGuild().createTextChannel(name)
                .setParent(category)
                .clearPermissionOverrides()
                .syncPermissionOverrides()
                .addRolePermissionOverride(event.getGuild().getRoleById("534588186546929679").getIdLong(), EnumSet.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_ATTACH_FILES, Permission.MESSAGE_SEND), null)
                .addRolePermissionOverride(event.getGuild().getRoleById("869524858663493632").getIdLong(), EnumSet.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_ATTACH_FILES, Permission.MESSAGE_SEND), null)
                .addRolePermissionOverride(event.getGuild().getRoleById("679015675221770282").getIdLong(), EnumSet.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_ATTACH_FILES, Permission.MESSAGE_SEND), null)
                .addRolePermissionOverride(event.getGuild().getRoleById("679014559373066240").getIdLong(), EnumSet.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_ATTACH_FILES, Permission.MESSAGE_SEND), null)
                .addRolePermissionOverride(event.getGuild().getPublicRole().getIdLong(), null, EnumSet.of(Permission.VIEW_CHANNEL))
                .addRolePermissionOverride(event.getGuild().getRoleById("702154112808124440").getIdLong(), null, EnumSet.of(Permission.VIEW_CHANNEL))
                .addMemberPermissionOverride(event.getMember().getIdLong(), EnumSet.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND, Permission.MESSAGE_ATTACH_FILES), null)
                .complete();
    }

    public static void create(ButtonInteractionEvent event, TicketType type) {
        if (Ticket.hasTicket(event.getUser(), type)) {
            String ticket_id = Ticket.getTicketChannel(event.getUser(), type).getId();
            event.reply("이미 채널이 열려있어요! <#" + ticket_id + ">").setEphemeral(true).queue();
            return;
        }
        String createAt = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
        String ticketAuthor = event.getMember().getId();

        EmbedBuilder builder = new EmbedBuilder()
                .setColor(Color.GREEN)
                .setTimestamp(new Date().toInstant());

        String threadName = null;
        TextChannel channel = null;
        ThreadChannel threadChannel = null;

        switch (type) {
            case SUPPORT -> {
                threadName = "일반-" + event.getUser().getAsTag() + "-" + createAt + "-" + ticketAuthor;
                threadChannel = createTicketThread(event, threadName);
                channel = createTicketChannel(event, TicketType.SUPPORT);
                Ticket.createTicket(channel, event.getUser(), TicketType.SUPPORT, threadChannel.getId());
                builder
                        .setTitle("문의 채널에 오신 것을 환영합니다!")
                        .setColor(Color.GREEN)
                        .setTimestamp(new Date().toInstant())
                        .setFooter("Powered By MCBOT")
                        .addField("[ 유의 사항 ]", """
                                 - 운영진도 플레이어분과 같은 한 명의 사람입니다. 서로 간의 상호존중을 부탁드립니다.
                                 - 해당 채널은 일반 문의를 하는 채널입니다. 소명문이나. 채팅 불가 관련 문의는 해당 서비스를 이용해주세요.
                                 - 운영진을 향한 일방적인 비난, 욕설 및 장난 섞인 발언은 즉시 영구 정지 조치합니다.
                                 - 모든 문의는 티켓 서비스의 질 향상을 위해 기록되고 있음을 미리 알립니다.
                                """, false)
                        .setDescription("문의하시기 전에 아래의 유의 사항을 읽어주시기를 바랍니다.");
                LOGGER.info("'{}' 님이 '일반' 티켓을 생성함", event.getUser().getAsTag());
            }
            case HANSEI -> {
                threadName = "이용정지-" + event.getUser().getAsTag() + "-" + createAt + "-" + ticketAuthor;
                threadChannel = createTicketThread(event, threadName);
                channel = createTicketChannel(event, TicketType.HANSEI);
                Ticket.createTicket(channel, event.getUser(), TicketType.HANSEI, threadChannel.getId());
                builder
                        .setTitle("이용 정지 소명 채널에 오신 것을 환영합니다!")
                        .setColor(Color.GREEN)
                        .setTimestamp(new Date().toInstant())
                        .setFooter("Powered By MCBOT")
                        .addField("[ 유의 사항 ]", """
                                 - 운영진도 플레이어분과 같은 한 명의 사람입니다. 서로 간의 상호존중을 부탁드립니다.
                                 - 운영진을 향한 일방적인 비난, 욕설 및 장난 섞인 발언은 즉시 영구 정지 조치합니다.
                                 - 모든 문의는 티켓 서비스의 질 향상을 위해 기록되고 있음을 미리 알립니다.

                                 - 이용 정지에 대한 소명은 최소 600자 내외로 최대한 육하원칙에 맞게끔 작성해주시기를 바랍니다.
                                 - 운영진의 확인이 조금 늦을 수 있습니다. 이 점, 양해 부탁드립니다.\
                                """, false)
                        .setDescription("문의하시기 전에 아래의 유의 사항을 읽어주시기를 바랍니다.");
                LOGGER.info("'{}' 님이 '일반' 티켓을 생성함", event.getUser().getAsTag());
            }
            case GAME_CHAT -> {
                threadName = "채금-" + event.getUser().getAsTag() + "-" + createAt + "-" + ticketAuthor;
                threadChannel = createTicketThread(event, threadName);
                channel = createTicketChannel(event, TicketType.GAME_CHAT);
                Ticket.createTicket(channel, event.getUser(), TicketType.GAME_CHAT, threadChannel.getId());
                builder
                        .setTitle("채팅 정지 문의 채널에 오신 것을 환영합니다!")
                        .setColor(Color.GREEN)
                        .setTimestamp(new Date().toInstant())
                        .setFooter("Powered By MCBOT")
                        .addField("[ 유의 사항 ]", """
                                         - 채팅의 문맥상 고의로 의심되는 경우, 해명이 필요할 수 있습니다.
                                         - 자신의 마지막 채팅을 기억한다면, 해당 채팅을 적어주시면 되겠습니다.
                                         - 간혹, MCBOT의 단어 필터링으로 인해 디스코드 역할이 회수되는 경우도 있습니다. 저희 운영진이 상태 파악 후 다시 되돌려드리니 안심하시기 바랍니다.\
                                        """,
                                false)
                        .setDescription("문의하시기 전에 아래의 유의 사항을 읽어주시기를 바랍니다.");
                LOGGER.info("'{}' 님이 '일반' 티켓을 생성함", event.getUser().getAsTag());
            }
            default -> {
            }
        }
        channel.sendMessage(event.getMember().getAsMention()).queue();
        channel.sendMessageEmbeds(builder.build()).setActionRow(closeBtn).queue();
    }
}
