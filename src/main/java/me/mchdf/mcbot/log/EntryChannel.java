package me.mchdf.mcbot.log;

import java.awt.Color;
import java.time.Instant;

import me.mchdf.mcbot.guild.GuildData;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.components.buttons.Button;

public class EntryChannel {

    public static Button cancel = Button.danger("btn:entryCh_cancel", "취소").withEmoji(Emoji.fromUnicode("❌"));

    public static void showEntrySettingInterface(SlashCommandInteractionEvent event, GuildData data) {
        EmbedBuilder builder = new EmbedBuilder();
        builder
            .setTitle("서버 입퇴장 로그 설정")
            .setColor(Color.CYAN)
            .setFooter(event.getGuild().getName())
            .setTimestamp(Instant.now())
            .setThumbnail(event.getGuild().getIconUrl())
            .setDescription("현재 서버에 입장/퇴장하는 유저들을 표시하는 로그 기능입니다.");
        
        if (data.hasEntryLogChannel()) {
            builder
                .addField("[ 현재 설정된 채널 ]", data.getEntryLogChannel().getAsMention(), true);
            Button re_set = Button.secondary("btn:entryCh_reset", "재설정").withEmoji(Emoji.fromUnicode("🔄"));
            event.replyEmbeds(builder.build()).addActionRow(re_set, cancel).queue();
        } else {
            builder
                .addField("[ 현재 설정된 채널 ]", "채널이 설정되어있지 않습니다.", true);
        }
    }
    
    public static void setEntryLogChannel(SlashCommandInteractionEvent event, GuildData data) {

    }

    public static void removeEntryLogChannel(SlashCommandInteractionEvent event, GuildData data) {

    }
}
