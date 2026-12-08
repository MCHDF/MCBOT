package me.mchdf.mcbot.report;

import me.mchdf.mcbot.database.SQLQuery;
import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.*;
import net.dv8tion.jda.api.entities.channel.concrete.Category;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.jetbrains.annotations.NotNull;

import java.awt.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.EnumSet;

public class ReportManagement extends ListenerAdapter {

    @Override
    public void onMessageReceived(@NotNull MessageReceivedEvent event) {
        if (event.getAuthor().isBot() || event.isWebhookMessage()) {
            return;
        }

        if (event.isFromThread()) {
            return;
        }

        if (!event.getGuild().getId().equals(Config.ZBC_GUILD_ID)) {
            return;
        }

        if (event.getMessage().getContentDisplay().equals(".report-setup")) {
            event.getMessage().delete().queue();
            TextChannel channel = event.getChannel().asTextChannel();
            EmbedBuilder builder = new EmbedBuilder().setTitle("CounterOnline Report Support").setColor(Color.RED)
                    .setDescription("""
                            신고 채널에 오신것을 환영합니다!
                            신고 티켓 서비스는 기존의 기록 비공개 채널의 단점과 익명성을 보완하고자 도입된 서비스입니다.
                            서비스를 이용하시기 전에, 아래의 유의 사항을 확인 하시기 바랍니다!
                            """)
                    .addField("[ 유의사항 ]",
                            """
                                     - 서버와 관련되지 않는 문의를 하시는 경우, 게임정지 및 디스코드 인증 회수 처리합니다.
                                     - 서비스를 오남용하는 경우에도 마찬가지로 처리합니다.
                                     - 신고와 동시에 증거 또는 증언 확보를 위해 모든 대화 및 첨부파일 등은 기록됩니다.
                                     - 서비스가 완벽한 상태가 아닙니다. 버그가 발견되면 즉각 버그 신고 부탁드립니다.
                                    """,
                            false)
                    .setFooter("Powered By MCBOT");
            channel.sendMessageEmbeds(builder.build())
                    .setComponents(ActionRow.of(Button.danger("report_ticket", "신고하기").withEmoji(Emoji.fromUnicode("🚨")))).queue();
        }
    }

    @Override
    public void onButtonInteraction(@NotNull ButtonInteractionEvent event) {
        User author = event.getUser();

        if (!event.isFromGuild()) {
            return;
        }

        if (!event.getGuild().getId().equals(Config.ZBC_GUILD_ID)) {
            return;
        }

        if (event.getComponentId().equals("report_ticket")) {
            if (SQLQuery.alreadyReportChannel(author)) {
                event.reply("채널이 이미 열려있어요!").setEphemeral(true).queue();
                return;
            }

            Category category = event.getGuild().getCategoryById("927920555699601429");
            TextChannel channel = event.getGuild().createTextChannel("신고-" + event.getUser().getName())
                    .setParent(category).clearPermissionOverrides().syncPermissionOverrides()
                    .addRolePermissionOverride(event.getGuild().getRoleById("671990343780270090").getIdLong(), EnumSet.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND, Permission.MESSAGE_ATTACH_FILES), null)
                    .addRolePermissionOverride(event.getGuild().getPublicRole().getIdLong(), null, EnumSet.of(Permission.VIEW_CHANNEL))
                    .addMemberPermissionOverride(event.getMember().getIdLong(), EnumSet.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND, Permission.MESSAGE_ATTACH_FILES), null)
                    .complete();
            String createAt = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
            String reportAuthor = event.getMember().getId();
            String threadName = "신고-" + createAt + "-" + reportAuthor;
            TextChannel thCh = event.getGuild().getTextChannelById("930615313396015114");

            event.getGuild().getTextChannelById("930615313396015114").getThreadChannels().forEach(System.out::println);
            ThreadChannel threadChannel = thCh.createThreadChannel(threadName).complete();

            SQLQuery.createReportChannel(channel, author, createAt, threadChannel.getId());

            MessageEmbed builder = new EmbedBuilder().setTitle("신고 채널에 오신 것을 환영합니다.").setColor(Color.RED)
                    .setTimestamp(new Date().toInstant()).setFooter("Powered By MCBOT")
                    .addField("[ 유의사항 ]",
                            """
                                     - 운영진도 유저분과 같은 한명의 사람입니다. 서로간의 상호존중을 부탁드립니다.
                                     - 운영진을 향한 일방적인 비난, 욕설 및 장난섞인 발언이 발각될 경우 즉시 영구정지 조치합니다.
                                     - 서버에 관한 신고를 하는 채널입니다. 이외의 문의는 문의 티켓 서비스를 이용해주세요!
                                     - 정확한 처리를 위해 증거 사진, 파일 등을 첨부하여주세요.
                                     - 모든 증거, 증언을 확보하기 위해 모든 대화 및 첨부파일은 기록됩니다.
                                     - 모든 대화 및 첨부파일은 티켓 서비스의 질 향상 및 운영진의 신고 처리 향상을 위해 기록되고 있음을 미리 알립니다.
                                    """,
                            false)
                    .setDescription("신고하시기 전에 아래의 유의사항을 읽어주시기 바랍니다.").build();
            channel.sendMessage(event.getMember().getAsMention()).queue();
            channel.sendMessageEmbeds(builder).queue();

            event.deferEdit().queue();
        }
    }
}
