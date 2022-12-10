package me.mchdf.mcbot;

import me.mchdf.mcbot.counteronline.task.ZBCVoiceChannel;
import me.mchdf.mcbot.database.PiSQL;

import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.guild.GuildManager;
import me.mchdf.mcbot.task.SaveGuildData;
import me.mchdf.mcbot.task.UserDataSaveTask;
import me.mchdf.mcbot.utils.Initializer;
import me.mchdf.mcbot.utils.SwearFilter;
import net.dv8tion.jda.api.OnlineStatus;
import net.dv8tion.jda.api.events.session.ReadyEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class Ready extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(Ready.class);

    @Override
    public void onReady(@NotNull ReadyEvent event) {
        LOGGER.info(event.getJDA().getSelfUser().getAsTag() + " 준비 완료");
        PiSQL.loadUsers();
        PiSQL.loadGuilds();
        Initializer.on();
        GuildManager.getData().getGuilds().forEach(id -> {
            GuildManager.getData().getGuildData(id).setSwearWords(SwearFilter.getSwearList());
            GuildManager.getData().getGuildData(id).setSpamWords(SwearFilter.getSpamList());
            if(GuildManager.getData().getGuildData(id).getCountChannelID() != null) {
                int memberCount = GuildManager.getData().getGuildData(id).getMemberCount();
                GuildManager.getData().getGuildData(id).getCountChannel().getManager().setName("멤버 수 : " + memberCount).queue();
            }
        });
        SaveGuildData saveGuildData = new SaveGuildData();
        saveGuildData.run();
        UserDataSaveTask saveTask = new UserDataSaveTask();
        saveTask.run();
        ZBCVoiceChannel vZbcVoiceChannel = new ZBCVoiceChannel();
        vZbcVoiceChannel.run();
        event.getJDA().getPresence().setStatus(OnlineStatus.ONLINE);
    }
}
