package me.mchdf.mcbot.log;

import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.components.selections.EntitySelectMenu;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.EntitySelectInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.awt.*;
import java.util.Objects;

public class MessageLogChannel extends ListenerAdapter {

    public static Button cancel = Button.danger("btn:msgLog_cancel", "🗑️");

    public static void showMessageLogSetter(SlashCommandInteractionEvent event) {
        GuildData data = GuildDataManager.getData().fromGuild(event.getGuild());

        Button msgDel = Button.primary("btn:msg_del_start", "삭제 로그 설정하기");
        Button msgUpdate = Button.primary("btn:msg_update_start", "수정 로그 설정하기");
        Button msgAll = Button.primary("btn:msg_all_start", "통합 설정하기");

        EmbedBuilder builder = new EmbedBuilder();
        builder
                .setColor(Color.CYAN)
                .setTitle("메시지 로그 설정")
                .setDescription("메시지 수정 및 삭제를 기록하기 위한 로그 채널을 설정합니다.\n\n> 채널은 통합 또는 개별로 설정할 수 있습니다.");

        if (data.hasMessageDeleteLogChannel() && !data.hasMessageUpdateLogChannel()) {
            builder
                    .addField("[ 삭제 로그 ]", data.getMessageDeleteLogChannel().getAsMention(), true)
                    .addField("[ 수정 로그 ]", "❌", true);
        } else if (!data.hasMessageDeleteLogChannel() && data.hasMessageUpdateLogChannel()) {
            builder
                    .addField("[ 삭제 로그 ]", "❌", true)
                    .addField("[ 수정 로그 ]", data.getMessageUpdateLogChannel().getAsMention(), true);
        } else if ((data.hasMessageDeleteLogChannel() && data.hasMessageUpdateLogChannel()) && (Objects.equals(data.getMessageDeleteLogChannelID(), data.getMessageUpdateLogChannelID()))) {
            builder
                    .addField("[ 통합 로그 ]", data.getMessageDeleteLogChannel().getAsMention(), true);
        } else if (data.hasMessageDeleteLogChannel() && data.hasMessageUpdateLogChannel()) {
            builder
                    .addField("[ 삭제 로그 ]", data.getMessageDeleteLogChannel().getAsMention(), true)
                    .addField("[ 수정 로그 ]", data.getMessageUpdateLogChannel().getAsMention(), true);
        } else {
            builder
                    .addField("[ 채널 ]", "❌", true);
        }

        event.replyEmbeds(builder.build()).setComponents(ActionRow.of(msgAll, msgDel, msgUpdate, cancel)).setEphemeral(true).queue();

    }

    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        switch (event.getComponentId()) {
            case "btn:msg_all_start":
                messageAllLogSetMain(event);
                break;
            case "btn:msg_del_start":
                break;
            case "btn:msg_update_start":
                break;
            case "btn:msgLog_cancel":
                event.editMessageEmbeds(
                        new EmbedBuilder()
                                .setTitle("취소")
                                .setDescription("명령을 취소하였습니다.")
                                .setColor(Color.decode("#FF4464"))
                                .build()
                ).setComponents().queue();
        }
    }

    public static void messageAllLogSetMain(ButtonInteractionEvent event) {
        GuildData data = GuildDataManager.getData().fromGuild(event.getGuild());
        EmbedBuilder builder = new EmbedBuilder();
        builder
                .setTitle("메시지 통합로그 설정")
                .setColor(Color.CYAN)
                .setDescription("메시지 삭제와 수정 로그 채널을 통합 관리합니다.");
        if ((data.hasMessageDeleteLogChannel() && data.hasMessageUpdateLogChannel()) && (Objects.equals(data.getMessageDeleteLogChannelID(), data.getMessageUpdateLogChannelID()))) {
            builder
                    .addField("[ 통합 로그 ]", data.getMessageDeleteLogChannel().getAsMention(), true);
            event.editMessageEmbeds(builder.build()).setComponents(
                    ActionRow.of(
                            Button.primary("btn:msg_all_reset", "재설정").withEmoji(Emoji.fromUnicode("🔄️")),
                            Button.secondary("btn:msg_all_disable", "비활성화").withEmoji(Emoji.fromUnicode("⛔")),
                            cancel
                    )
            ).queue();
        } else {
            builder
                    .addField("[ 삭제 로그 ]", data.hasMessageDeleteLogChannel() ? data.getMessageDeleteLogChannel().getAsMention() : "❌", true)
                    .addField("[ 수정 로그 ]", data.hasMessageUpdateLogChannel() ? data.getMessageUpdateLogChannel().getAsMention() : "❌", true);
            event.editMessageEmbeds(builder.build()).setComponents(
                    ActionRow.of(
                            Button.primary("btn:msg_all_set", "시작하기").withEmoji(Emoji.fromUnicode("🛠️")),
                            cancel
                    )
            ).queue();
        }
    }

    public static Button allSet = Button.primary("btn:msg_all_set_confirm", "확정하기").withDisabled(true);

    public static void messageAllLogSetter(ButtonInteractionEvent event) {
        EntitySelectMenu menu = EntitySelectMenu.create("menu:message_all_select", EntitySelectMenu.SelectTarget.CHANNEL).build();
        EmbedBuilder builder = new EmbedBuilder();
        builder
                .setTitle("메시지 로그 통합 설정")
                .setColor(Color.CYAN)
                .setDescription("메시지 삭제 및 수정 로그를 통합 표시할 채널을 선택해주세요!");
        event.editMessageEmbeds(builder.build()).setComponents(
                ActionRow.of(menu),
                ActionRow.of(allSet, cancel)
        ).queue();
    }

    public static void messageDeleteLogSetter() {

    }

    public static void messageUpdateLogSetter() {

    }

    @Override
    public void onEntitySelectInteraction(EntitySelectInteractionEvent event) {
        switch (event.getComponentId()) {
            case "menu:message_all_select" -> {
                GuildDataManager.getData().fromGuild(event.getGuild()).setTmpImentionableChannel(event.getValues().get(0));
                EmbedBuilder builder = new EmbedBuilder();
                builder
                        .setTitle("메시지 로그 통합 설정")
                        .setColor(Color.CYAN)
                        .setDescription("메시지 삭제 및 수정 로그를 통합 표시할 채널을 선택해주세요!")
                        .addField("[ 선택된 채널 ]", GuildDataManager.getData().fromGuild(event.getGuild()).getTmpImentionableChannel().getAsMention(), true);
            }
        }
    }
}
