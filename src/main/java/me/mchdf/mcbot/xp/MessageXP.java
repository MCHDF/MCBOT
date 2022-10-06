package me.mchdf.mcbot.xp;

import me.mchdf.mcbot.user.UserData;
import me.mchdf.mcbot.user.UserDataManager;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.ThreadLocalRandom;

public class MessageXP extends ListenerAdapter {
    @Override
    public void onMessageReceived(@NotNull MessageReceivedEvent event) {
        UserData userData = UserDataManager.getData().getUserData(event.getAuthor());
        if (userData != null && userData.isAllowedXP()) {
            int xp = ThreadLocalRandom.current().nextInt(1, 5);
            userData.addXP(xp);
        }
    }
}
