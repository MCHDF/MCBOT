package me.mchdf.mcbot.guild;

import java.time.Instant;

import me.mchdf.mcbot.database.query.LogConfigs;
import me.mchdf.mcbot.database.query.Messages;
import me.mchdf.mcbot.database.query.Ticket;
import me.mchdf.mcbot.log.LogConfig;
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
        if (!event.isFromGuild()) {
            return;
        }

        // 채널(스레드 포함)이 삭제되면 그 안의 메시지에 대한 삭제 이벤트가 오지 않으므로 채널 단위로 기록
        int deleted = Messages.markChannelDeleted(event.getChannel().getIdLong(), Instant.now());
        if (deleted > 0) {
            LOGGER.info("채널 삭제로 메시지 {}건을 삭제로 기록 ({})", deleted, event.getChannel().getId());
        }

        // 티켓 채널을 직접 삭제한 경우 티켓 기록도 지운다 (티켓이 아니면 지워지는 행이 없음).
        if (event.getChannelType() == ChannelType.TEXT) {
            Ticket.deleteTicketByChannelId(event.getChannel().getId());
        }

        GuildData data = GuildDataManager.getData().fromGuild(event.getGuild().getId());

        // 로그 설정(기본 채널 · 카테고리 채널 · 제외 채널)에 쓰이던 채널이면 설정에서 뺌
        if (data != null) {
            long channelId = event.getChannel().getIdLong();
            LogConfig config = data.getLogConfig();
            if (config.isUsing(channelId)) {
                LogConfig updated = config.withoutChannel(channelId);
                if (LogConfigs.save(event.getGuild().getIdLong(), updated, null)) {
                    data.setLogConfig(updated);
                    LOGGER.info("채널 삭제로 로그 설정에서 제외 (guild {}, channel {})", event.getGuild().getId(), channelId);
                }
            }
        }

        if (event.getChannelType() == ChannelType.VOICE) {
            VoiceChannel vChannel = event.getChannel().asVoiceChannel();
            if (data != null && vChannel.getId().equals(data.getCountChannelID())) {
                data.removeCountChannel();
                LOGGER.debug("길드[" + event.getGuild().getId() + "]의 카운트 채널[" + vChannel.getId() + "]이 삭제됨.");
            }
        }
    }
}
