package me.mchdf.mcbot.log;

import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.buttons.Button;

import java.awt.*;
import java.util.Objects;

public class MessageLogChannel extends ListenerAdapter {

    public static Button cancel = Button.danger("btn:msgLog_cancel", "🗑️");

    public static void showMessageLogSetMain(SlashCommandInteractionEvent event) {
        GuildData data = GuildDataManager.getData().fromGuild(event.getGuild());

        Button msgDel = Button.primary("btn:msg_del_start", "삭제 로그 설정하기");
        Button msgUpdate = Button.primary("btn:msg_update_start", "수정 로그 설정하기");
        Button msgAll = Button.primary("btn:msg_all_start", "통합 설정하기");

        EmbedBuilder builder = new EmbedBuilder();
        builder
                .setColor(Color.CYAN)
                .setTitle("메시지 로그 설정")
                .setDescription("메시지 수정 및 삭제를 기록하기 위한 로그 채널을 설정합니다.");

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

        event.replyEmbeds(builder.build()).setActionRow(msgAll, msgDel, msgUpdate, cancel).setEphemeral(true).queue();

    }

    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        switch (event.getComponentId()) {
            case "btn:msg_all_start":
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

    public static void messageAllLogSetter(ButtonInteractionEvent event) {
        GuildData data = GuildDataManager.getData().fromGuild(event.getGuild());
        EmbedBuilder builder = new EmbedBuilder();
        builder
                .setTitle("메시지 통합로그 설정")
                .setColor(Color.CYAN)
                .setDescription("메시지 삭제와 수정 로르 채널을 통합 관리합니다.");
    }

    public static void messageDeleteLogSetter() {

    }

    public static void messageUpdateLogSetter() {

    }
}
