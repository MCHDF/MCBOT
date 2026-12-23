package me.mchdf.mcbot.ticket;

import java.awt.Color;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.database.query.TicketConfigs;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.exceptions.ErrorResponseException;
import net.dv8tion.jda.api.requests.ErrorResponse;

/** 티켓 버튼이 달린 안내문(패널)을 채널에 올리고, 설정이 바뀌면 올려 둔 안내문을 고친다. */
public final class TicketPanels {

    private static final Logger LOGGER = LoggerFactory.getLogger(TicketPanels.class);
    /** 뒤에 {@link TicketButton#id()}가 붙는다. */
    public static final String OPEN_PREFIX = "ticket:open:";
    /** 관리 홈페이지의 요청은 10초 안에 끝나야 한다. */
    private static final long REQUEST_TIMEOUT_SECONDS = 4;

    private TicketPanels() {
    }

    static @NotNull MessageEmbed embed(@NotNull TicketConfig config) {
        return new EmbedBuilder()
                .setTitle(config.panelTitle())
                .setDescription(config.panelDescription())
                .setColor(Color.GREEN)
                .build();
    }

    /** 안내문의 버튼 줄. 버튼이 없으면 비어 있다. 티켓이나 그 버튼을 꺼 두면 눌리지 않게 한다. */
    public static @NotNull List<ActionRow> buttons(@NotNull TicketConfig config) {
        List<Button> buttons = config.buttons().stream()
                .filter(button -> button.id() != TicketButton.NEW)
                .map(button -> {
                    Button result = Button.primary(OPEN_PREFIX + button.id(), button.label())
                            .withDisabled(!config.enabled() || !button.enabled());
                    return button.emoji() == null ? result : result.withEmoji(Emoji.fromFormatted(button.emoji()));
                })
                .toList();
        return buttons.isEmpty() ? List.of() : List.of(ActionRow.of(buttons));
    }

    /**
     * 안내문을 새로 올리고 그 위치를 기록한다. 전에 올린 안내문은 지운다. 응답을 기다리므로 이벤트 스레드에서 부르지 않는다.
     *
     * @throws RuntimeException 올리지 못했거나 위치를 기록하지 못한 경우 (올린 안내문은 지운 뒤 던진다)
     */
    public static @NotNull TicketConfig post(@NotNull TextChannel channel, @NotNull TicketConfig config) {
        Message message = channel.sendMessageEmbeds(embed(config)).setComponents(buttons(config))
                .timeout(REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS).complete();
        TicketConfig.Panel panel = new TicketConfig.Panel(channel.getIdLong(), message.getIdLong());
        if (!TicketConfigs.savePanel(channel.getGuild().getIdLong(), panel)) {
            message.delete().queue(null, error -> LOGGER.warn("기록하지 못한 티켓 안내문을 지우지 못함: {}", message.getId(), error));
            throw new IllegalStateException("티켓 안내문 위치를 저장하지 못함 (guild " + channel.getGuild().getId() + ")");
        }
        deleteOld(channel.getGuild(), config.panel());
        return config.withPanel(panel);
    }

    private static void deleteOld(Guild guild, @Nullable TicketConfig.Panel old) {
        TextChannel channel = old == null ? null : guild.getTextChannelById(old.channelId());
        if (channel == null) {
            return;
        }
        try {
            channel.deleteMessageById(old.messageId()).queue(null,
                    error -> LOGGER.info("이전 티켓 안내문을 지우지 못함: {}", old.messageId(), error));
        } catch (RuntimeException e) {
            LOGGER.info("이전 티켓 안내문을 지우지 못함: {}", old.messageId(), e);
        }
    }

    /**
     * 올려 둔 안내문을 지금 설정대로 고친다. 응답을 기다리므로 이벤트 스레드에서 부르지 않는다.
     *
     * @return 고친 뒤의 설정. 안내문이 Discord에서 지워졌으면 panel이 null
     * @throws RuntimeException 안내문은 남아 있지만 고치지 못한 경우
     */
    public static @NotNull TicketConfig refresh(@NotNull Guild guild, @NotNull TicketConfig config) {
        TicketConfig.Panel panel = config.panel();
        if (panel == null) {
            return config;
        }
        TextChannel channel = guild.getTextChannelById(panel.channelId());
        if (channel != null) {
            try {
                channel.editMessageEmbedsById(panel.messageId(), embed(config)).setComponents(buttons(config))
                        .timeout(REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS).complete();
                return config;
            } catch (ErrorResponseException e) {
                if (e.getErrorResponse() != ErrorResponse.UNKNOWN_MESSAGE && e.getErrorResponse() != ErrorResponse.UNKNOWN_CHANNEL) {
                    throw e;
                }
            }
        }
        LOGGER.info("올려 둔 티켓 안내문이 사라짐 (guild {}, message {})", guild.getId(), panel.messageId());
        TicketConfigs.savePanel(guild.getIdLong(), null);
        return config.withPanel(null);
    }
}
