package me.mchdf.mcbot.game;

import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class Counting extends ListenerAdapter {

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("c")) {
            return;
        }

        GuildData data = GuildDataManager.getData().fromGuild(event.getGuild().getId());
        data.addFun_Count();
        event.reply(String.valueOf(data.getFun_count())).queue();
    }
}
