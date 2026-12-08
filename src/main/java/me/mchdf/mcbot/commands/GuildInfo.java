package me.mchdf.mcbot.commands;

import me.mchdf.mcbot.Main;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.awt.Color;
import java.time.Instant;

public class GuildInfo extends ListenerAdapter {

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (event.getName().equals("guild-info")) {
            String guildName = event.getGuild().getName();
            final Guild GUILD = event.getGuild();
            final User OWNER = Main.bot.retrieveUserById(GUILD.getOwnerId()).complete();
            EmbedBuilder embed = new EmbedBuilder()
                    .setTitle(guildName)
                    .setDescription("'" + guildName + "'에 대한 간단한 정보를 표시합니다.")
                    .addField("[ 길드 소유자 ]", OWNER.getGlobalName(), true)
                    .addField("[ 길드 생성일 ]", "<t:" + GUILD.getTimeCreated().toEpochSecond() + ":D>", true)
                    .addBlankField(true)
                    .addField("[ 멤버 ]", "**" + GUILD.getMemberCount() + "**명", true)
                    .addField("[ 채널 ]", "**" + GUILD.getChannels().size() + "**개", true);
            StringBuilder emojis = new StringBuilder();
            for (int i = 0; i < GUILD.getEmojis().size(); i++) {
                if (i > 11) {
                    break;
                }
                if(GUILD.getEmojis().get(i).isAnimated()) {
                    emojis.append("<a:").append(GUILD.getEmojis().get(i).getName()).append(":").append(GUILD.getEmojis().get(i).getId()).append(">");
                } else {
                    emojis.append("<:").append(GUILD.getEmojis().get(i).getName()).append(":").append(GUILD.getEmojis().get(i).getId()).append(">");
                }
                
            }
                    embed
                    .addField("[ 이모티콘 ]", emojis + " +" + (GUILD.getEmojis().size() - 11) + "개", true)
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
                    .setImage(GUILD.getBannerUrl() + "?size=1024");

            event.replyEmbeds(embed.build()).setEphemeral(true).queue();
        }
    }
}
