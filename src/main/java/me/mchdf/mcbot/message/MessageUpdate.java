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

import org.jetbrains.annotations.NotNull;

public class MessageUpdate extends ListenerAdapter {

    @Override
    public void onMessageUpdate(@NotNull MessageUpdateEvent event) {

        if (event.getAuthor().isBot() || event.getMessage().isWebhookMessage()) {
            return;
        }

        if (!Messages.hasMessage(event.getMessageId())) {
            return;
        }
        
        GuildData data = GuildDataManager.getData().fromGuild(event.getGuild());

        TextChannel updateLogChannel = data.getMessageUpdateLogChannel();

        OffsetDateTime editedAt = event.getMessage().getTimeEdited();
        String updateDate = String.valueOf(editedAt != null ? editedAt.toEpochSecond() : Instant.now().getEpochSecond());
        String updatedMessage = event.getMessage().getContentDisplay();
        Message m = event.getMessage();

        String message = Messages.getMessage(event.getMessageId());

        if(message == null || message.isBlank()) {
            message = "None";
        }

        Messages.updateMessage(event.getMessageId(), updatedMessage, updateDate);

        MessageEmbed embed = new EmbedBuilder()
                .setTitle("메시지 수정")
                .addField("[ 수정 전 ]", this.updateMessageFormat(message), true)
                .addField("[ 수정 후 ]", this.updateMessageFormat(updatedMessage), true)
                .addField("[ 태그 ]", event.getAuthor().getAsMention(), false)
                .addField("[ 채널 ]", event.getChannel().getAsMention(), true)
                .addField("[ 이동 ]", "[Click here!](" + m.getJumpUrl() + ")", false)
                .setColor(Color.ORANGE)
                .setTimestamp(Instant.now())
                .build();
        updateLogChannel.sendMessageEmbeds(embed).queue();

    }

    private String updateMessageFormat(String message) {
        return (message.startsWith("```") ? "" : "```") + message + (message.endsWith("```") ? "" : "```");
    }
}