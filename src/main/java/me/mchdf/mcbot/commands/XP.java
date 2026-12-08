package me.mchdf.mcbot.commands;

import java.io.File;
import java.security.NoSuchAlgorithmException;

import me.mchdf.mcbot.database.query.DsUser;
import me.mchdf.mcbot.users.UserDataManager;
import me.mchdf.mcbot.xp.XPManager;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.utils.FileUpload;

public class XP extends ListenerAdapter {


    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if(!event.getName().equals("xp")) {
            return;
        }

        switch (event.getOption("option").getAsString()) {
            case "xp_ranking" -> {
                showRanking(event);
            }
            case "xp_card" -> {
                if (!UserDataManager.getData().contains(event.getUser())) {
                    UserDataManager.getData().addUser(event.getUser());
                    DsUser.initNewUser(event.getUser());
                    try {
                        UserDataManager.getData().fromUser(event.getUser()).addXP();
                    } catch (NoSuchAlgorithmException e) {
                        throw new RuntimeException(e);
                    }
                }
        
                File file = XPManager.getUserXPRank(event.getMember());
                event.replyFiles(FileUpload.fromData(file)).queue();
                file.delete();
            }
            case "xp_card_color" -> {
                
            }
        }
    }

    public static void showRanking(SlashCommandInteractionEvent event) {
        event.replyEmbeds(XPManager.getMCXPRanking(event.getUser())).queue();
    }
}
