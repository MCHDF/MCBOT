package me.mchdf.mcbot;

import me.mchdf.mcbot.counteronline.task.ZBCVoiceChannel;
import me.mchdf.mcbot.database.PiSQL;

import me.mchdf.mcbot.task.TicketThreadLife;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildManager;
import me.mchdf.mcbot.task.SaveGuildData;
import me.mchdf.mcbot.utils.Config;
import me.mchdf.mcbot.utils.Initializer;
import me.mchdf.mcbot.utils.SwearFilter;
import net.dv8tion.jda.api.OnlineStatus;
import net.dv8tion.jda.api.events.session.ReadyEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.util.Objects;

public class Ready extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(Ready.class);

    @Override
    public void onReady(@NotNull ReadyEvent event) {
        LOGGER.info(event.getJDA().getSelfUser().getAsTag() + " 준비 완료");
        PiSQL.loadData();
        Initializer.on();
        GuildManager.getData().getGuilds().forEach(id -> {
            GuildData guildData = GuildManager.getData().getGuildData(id);
            guildData.setSwearWords(SwearFilter.getSwearList());
            guildData.setSpamWords(SwearFilter.getSpamList());
            if (Objects.equals(id, Config.ZBC_GUILD_ID)) {
                guildData.addSpamWords("@everyone");
            }
            if (guildData.getCountChannelID() != null) {
                int memberCount = guildData.getMemberCount();
                guildData.getCountChannel().getManager().setName("멤버 수 : " + memberCount).queue();
            }
        });

        SaveGuildData saveGuildData = new SaveGuildData();
        ZBCVoiceChannel vZbcVoiceChannel = new ZBCVoiceChannel();
        TicketThreadLife threadLife = new TicketThreadLife();

        saveGuildData.run();
        vZbcVoiceChannel.run();
        threadLife.run();
        
        event.getJDA().getPresence().setStatus(OnlineStatus.ONLINE);
    }
}
