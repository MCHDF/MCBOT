package me.mchdf.mcbot.commands;

import java.awt.Color;
import java.time.Instant;

import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class Ping extends ListenerAdapter {

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {

        if (!event.getName().equals("ping")) {
            return;
        }

        // getRestPing()은 실제 요청을 보내 측정하는 RestAction이므로, 먼저 응답을 예약하고 결과로 채운다.
        event.deferReply(true).queue();
        event.getJDA().getRestPing().queue(
                restPing -> event.getHook().sendMessageEmbeds(buildEmbed(event, restPing + "ms")).queue(),
                error -> event.getHook().sendMessageEmbeds(buildEmbed(event, "측정 실패")).queue());
    }

    private static MessageEmbed buildEmbed(SlashCommandInteractionEvent event, String restPing) {
        return new EmbedBuilder()
                .setTitle("Ping!")
                .setColor(Color.GREEN)
                .setTimestamp(Instant.now())
                .setDescription("저와의 거리는 이정도네요!")
                .addField("Rest Ping", "```" + restPing + "```", true)
                .addField("Gateway Ping", "```" + event.getJDA().getGatewayPing() + "ms```", true)
                .setFooter("Powered by MCBOT")
                .build();
    }
}
