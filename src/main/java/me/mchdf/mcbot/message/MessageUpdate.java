package me.mchdf.mcbot.message;

import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import me.mchdf.mcbot.database.query.Messages;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.events.message.MessageUpdateEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.awt.*;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;

import org.jetbrains.annotations.NotNull;

public class MessageUpdate extends ListenerAdapter {

    @Override
    public void onMessageUpdate(@NotNull MessageUpdateEvent event) {

        if (!event.isFromGuild() || event.getAuthor().isBot() || event.getMessage().isWebhookMessage()) {
            return;
        }

        Message m = event.getMessage();
        OffsetDateTime editedAt = m.getTimeEdited() != null ? m.getTimeEdited() : OffsetDateTime.now();

        // 저장된 적 없는 메시지이거나, 내용이 그대로면(링크 미리보기 갱신 등) 기록하지 않음
        Optional<Messages.Edit> edit = Messages.edit(m.getIdLong(), m.getContentDisplay(), editedAt);
        if (edit.isEmpty()) {
            return;
        }

        GuildData data = GuildDataManager.getData().fromGuild(event.getGuild());
        if (data == null || !data.hasMessageUpdateLogChannel()) {
            return;
        }
        TextChannel updateLogChannel = data.getMessageUpdateLogChannel();
        if (updateLogChannel == null) {
            return;
        }

        MessageEmbed embed = new EmbedBuilder()
                .setTitle("메시지 수정")
                .addField("[ 수정 전 ]", this.updateMessageFormat(edit.get().previousContent()), true)
                .addField("[ 수정 후 ]", this.updateMessageFormat(edit.get().newContent()), true)
                .addField("[ 태그 ]", event.getAuthor().getAsMention(), false)
                .addField("[ 채널 ]", event.getChannel().getAsMention(), true)
                .addField("[ 이동 ]", "[Click here!](" + m.getJumpUrl() + ")", false)
                .setColor(Color.ORANGE)
                .setTimestamp(Instant.now())
                .build();
        updateLogChannel.sendMessageEmbeds(embed).queue();

    }

    private String updateMessageFormat(String message) {
        if (message == null || message.isBlank()) {
            message = "None";
        }
        // 임베드 필드는 1024자 제한
        String body = message.startsWith("```") && message.endsWith("```") && message.length() >= 6
                ? message.substring(3, message.length() - 3)
                : message;
        if (body.length() > MessageEmbed.VALUE_MAX_LENGTH - 6) {
            body = body.substring(0, MessageEmbed.VALUE_MAX_LENGTH - 7) + "…";
        }
        return "```" + body + "```";
    }
}
