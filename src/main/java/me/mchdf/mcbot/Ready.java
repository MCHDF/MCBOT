package me.mchdf.mcbot;

import me.mchdf.mcbot.database.PiSQL;
import me.mchdf.mcbot.database.query.Messages;

import me.mchdf.mcbot.task.PurgeDeletedUsers;
import me.mchdf.mcbot.task.SaveUserData;
import me.mchdf.mcbot.task.TicketThreadLife;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import me.mchdf.mcbot.task.SaveGuildData;
import me.mchdf.mcbot.utils.Initializer;
import net.dv8tion.jda.api.OnlineStatus;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.events.session.ReadyEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class Ready extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(Ready.class);

    @Override
    public void onReady(@NotNull ReadyEvent event) {
        LOGGER.info(event.getJDA().getSelfUser().getGlobalName() + " 준비 완료");
        PiSQL.loadData();
        // 이전 데이터의 messages.guild_id 채우기 (봇이 볼 수 있는 채널만)
        Messages.backfillGuildIds(event.getJDA());
        Initializer.on();
        GuildDataManager.getData().getGuildList().forEach(id -> {
            GuildData guildData = GuildDataManager.getData().fromGuild(id);
            Guild guild = event.getJDA().getGuildById(id);
            if (guildData != null && guild != null) {
                guildData.updateCountChannelName(guild.getMemberCount());
            }
        });

        SaveGuildData saveGuildData = new SaveGuildData();
        SaveUserData saveUserData = new SaveUserData();
        TicketThreadLife threadLife = new TicketThreadLife();

        saveUserData.run();
        saveGuildData.run();
        threadLife.run();
        new PurgeDeletedUsers().run(event.getJDA());
        
        event.getJDA().getPresence().setStatus(OnlineStatus.ONLINE);
    }
}
