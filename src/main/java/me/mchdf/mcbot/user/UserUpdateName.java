package me.mchdf.mcbot.user;

import net.dv8tion.jda.api.events.user.update.UserUpdateNameEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class UserUpdateName extends ListenerAdapter {

    @Override
    public void onUserUpdateName(UserUpdateNameEvent event) {
        String newName = event.getNewName();
        UserData data = UserDataManager.getData().getUserData(event.getUser());
        data.setName(newName);
    }

}
