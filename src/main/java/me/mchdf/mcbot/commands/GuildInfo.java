package me.mchdf.mcbot.commands;

import me.mchdf.mcbot.Main;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.awt.Color;
import java.time.Instant;

import org.jetbrains.annotations.NotNull;

public class GuildInfo extends ListenerAdapter {

    /* Todo
     * Slash 전환
     */
    @Override
    public void onMessageReceived(@NotNull MessageReceivedEvent event) {
        if (!event.isFromGuild() || event.isWebhookMessage()) {
            return;
        }

        if (event.getMessage().getContentDisplay().equals("!길드")) {
            if(!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
                return;
            }
            String guildName = event.getGuild().getName();
            final Guild GUILD = event.getGuild();
            final User owner = Main.bot.retrieveUserById(GUILD.getOwnerId()).complete();
            EmbedBuilder embed = new EmbedBuilder()
            .setTitle(guildName)
            .setDescription("'" + guildName + "'에 대한 간단한 정보를 표시합니다.")
            .addField("[ 길드 소유자 ]", owner.getAsMention(), true)
            .addField("[ 길드 생성일 ]", "<t:" + GUILD.getTimeCreated().toEpochSecond() + ":D>", true)
            .addBlankField(true)
            .addField("[ 멤버 ]", "**" + GUILD.getMemberCount() + "**명", true)
            .addField("[ 채널 ]", "**" + GUILD.getChannels().size() + "**개", true)
            .addField("[ 이모티콘 ]", "**" + GUILD.getEmojis().size() + "**개",true)
            .setTimestamp(Instant.now());
            
            if (GUILD.getBoostCount() > 0) {
                embed.setColor(Color.MAGENTA)
                .addField("[ 부스트 ]", "**" + GUILD.getBoostCount() + "**개", true)
                .addField("[ 티어 ]", "**" + GUILD.getBoostTier() + "**", true);
            } else {
                embed.setColor(Color.CYAN);
            }

            embed
            .setThumbnail(GUILD.getIconUrl())
            .setImage(GUILD.getBannerUrl());

            event.getChannel().sendMessageEmbeds(embed.build()).queue();
        }
    }
}
