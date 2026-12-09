package me.mchdf.mcbot.guild;

import java.awt.Color;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.Date;

import me.mchdf.mcbot.log.LogEvent;
import me.mchdf.mcbot.log.LogRouter;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel;
import net.dv8tion.jda.api.events.guild.member.GuildMemberRemoveEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GuildMemberRemove extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(GuildMemberRemove.class);

    @Override
    public void onGuildMemberRemove(@NotNull GuildMemberRemoveEvent event) {
        GuildData guildData = GuildDataManager.getData().fromGuild(event.getGuild());
        if (guildData == null) {
            return;
        }
        TextChannel logChannel = LogRouter.target(event.getGuild(), LogEvent.MEMBER_LEAVE, event.getUser().isBot());
        VoiceChannel countChannel = guildData.getCountChannel();
        User user = event.getUser();
        guildData.removeMemberCount();
        if (logChannel != null) {
            Date date = new Date();
            String dateStr = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS").format(date);
            MessageEmbed embed = new EmbedBuilder()
                    .setTitle("안녕히가세요..")
                    .setColor(Color.RED)
                    .setTimestamp(Instant.now())
                    .setThumbnail(user.getAvatarUrl()).setFooter(event.getGuild().getName())
                    .addField("[ 이름 ]", user.getName(), true)
                    .addField("[ 태그 ]", user.getAsMention(), true)
                    .addBlankField(true)
                    .addField("[ Time ]", dateStr, true)
                    .addField("[ Epoch ]", String.valueOf(date.getTime()), true)
                    .build();
            logChannel.sendMessageEmbeds(embed).queue();
        }

        if (countChannel != null) {
            countChannel.getManager().setName(guildData.getCountChannelTitle() + guildData.getMemberCount()).queue();
            LOGGER.debug("'" + event.getGuild().getName() + "' 길드에서 유저 제거 (" + guildData.getMemberCount() + ")");
        }
    }
}
