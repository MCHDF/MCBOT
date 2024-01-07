package me.mchdf.mcbot.guild;

import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel;
import net.dv8tion.jda.api.events.channel.ChannelDeleteEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GuildChannelDelete extends ListenerAdapter{

    private static final Logger LOGGER = LoggerFactory.getLogger(GuildChannelDelete.class);
    @Override
    public void onChannelDelete(ChannelDeleteEvent event) {
        if (event.getChannelType() == ChannelType.VOICE) {
            GuildData data = GuildDataManager.getData().fromGuild(event.getGuild().getId());
            VoiceChannel vChannel = event.getChannel().asVoiceChannel();
            if (vChannel.getId().equals(data.getCountChannelID())) {
                data.removeCountChannel();
                LOGGER.debug("길드[" + event.getGuild().getId() + "]의 카운트 채널[" + vChannel.getId() + "]이 삭제됨.");
            }
        }
    }
}
