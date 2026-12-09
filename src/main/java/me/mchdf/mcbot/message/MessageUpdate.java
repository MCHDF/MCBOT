package me.mchdf.mcbot.message;

import me.mchdf.mcbot.log.LogCards;
import me.mchdf.mcbot.log.LogEvent;
import me.mchdf.mcbot.log.LogRouter;
import me.mchdf.mcbot.database.query.Messages;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.events.message.MessageUpdateEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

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

        TextChannel updateLogChannel = LogRouter.target(event.getGuild(), LogEvent.MESSAGE_UPDATE, false, event.getGuildChannel());
        if (updateLogChannel == null) {
            return;
        }

        LogCards.send(updateLogChannel, LogCards.messageUpdated(event.getGuildChannel(), event.getAuthor(),
                edit.get().previousContent(), edit.get().newContent(), m.getTimeCreated(), editedAt, m.getJumpUrl())).queue();
    }
}
