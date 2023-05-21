package me.mchdf.mcbot.commands;

import java.io.File;
import java.security.NoSuchAlgorithmException;

import me.mchdf.mcbot.database.query.DsUser;
import me.mchdf.mcbot.users.UserDataManager;
import me.mchdf.mcbot.xp.XPManager;
import net.dv8tion.jda.api.utils.FileUpload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class XPRank extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(XPRank.class);

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("rank")) {
            return;
        }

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
}
