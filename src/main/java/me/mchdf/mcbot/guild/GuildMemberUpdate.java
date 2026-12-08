package me.mchdf.mcbot.guild;

import me.mchdf.mcbot.users.UserDataManager;
import net.dv8tion.jda.api.events.guild.member.GuildMemberUpdateEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class GuildMemberUpdate extends ListenerAdapter {

    @Override
    public void onGuildMemberUpdate(GuildMemberUpdateEvent event) {
        if (UserDataManager.getData().contains(event.getUser())) {
             UserDataManager.getData().fromUser(event.getUser()).setName(event.getUser().getName());
        }
    }
}
