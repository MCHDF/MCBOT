package me.mchdf.mcbot.guild;

import me.mchdf.mcbot.log.LogCards;
import me.mchdf.mcbot.log.LogEvent;
import me.mchdf.mcbot.log.LogRouter;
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
            LogCards.send(logChannel, LogCards.memberLeft(event.getGuild(), user, event.getMember())).queue();
        }

        if (countChannel != null) {
            countChannel.getManager().setName(guildData.getCountChannelTitle() + guildData.getMemberCount()).queue();
            LOGGER.debug("'" + event.getGuild().getName() + "' 길드에서 유저 제거 (" + guildData.getMemberCount() + ")");
        }
    }
}
