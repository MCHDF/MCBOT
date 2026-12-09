package me.mchdf.mcbot.guild;

import me.mchdf.mcbot.log.LogCards;
import me.mchdf.mcbot.log.LogEvent;
import me.mchdf.mcbot.log.LogRouter;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel;
import net.dv8tion.jda.api.events.guild.member.GuildMemberJoinEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GuildMemberAdd extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(GuildMemberAdd.class);

    @Override
    public void onGuildMemberJoin(@NotNull GuildMemberJoinEvent event) {
        GuildData guildData = GuildDataManager.getData().fromGuild(event.getGuild());
        if (guildData == null) {
            return;
        }
        TextChannel logChannel = LogRouter.target(event.getGuild(), LogEvent.MEMBER_JOIN, event.getUser().isBot());
        VoiceChannel countChannel = guildData.getCountChannel();
        guildData.addMemberCount();
        if (logChannel != null) {
            LogCards.send(logChannel, LogCards.memberJoined(event.getMember())).queue();
        }
        if (countChannel != null) {
            countChannel.getManager().setName(guildData.getCountChannelTitle() + guildData.getMemberCount()).queue();
            LOGGER.debug("'" + event.getGuild().getName() + "' 길드에 유저 추가 (" + guildData.getMemberCount() + ")");
        }
    }
}
