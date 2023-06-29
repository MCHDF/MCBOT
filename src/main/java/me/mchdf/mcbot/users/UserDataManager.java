package me.mchdf.mcbot.users;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import net.dv8tion.jda.api.entities.User;

import java.util.HashMap;

public class UserDataManager {

    private static UserDataManager userDataManager = null;

    private final HashMap<String, UserData> userDataMap;
    private ObjectList<String> userList = new ObjectArrayList<>();

    private UserDataManager() {
        this.userDataMap = new HashMap<>();
    }

    public static UserDataManager getData() {
        if (userDataManager == null) {
            userDataManager = new UserDataManager();
        }
        return userDataManager;
    }

    public UserData fromUser(String id) {
        return this.userDataMap.get(id);
    }

    public UserData fromUser(User user) {
        return this.userDataMap.get(user.getId());
    }

    public void addUser(String id, UserData data) {
        this.userDataMap.put(id, data);
        this.userList.add(id);
    }

    public void addUser(User user) {
        this.userDataMap.put(user.getId(), new UserData(user));
        this.userList.add(user.getId());
    }

    public void initUser(User user) {

    }

    public void removeUser(User user) {
        this.userDataMap.remove(user.getId());
        this.userList.remove(user.getId());
    }

    public void removeUser(String id) {
        this.userDataMap.remove(id);
        this.userList.remove(id);
    }

    public boolean contains(User user) {
        return this.userDataMap.containsKey(user.getId());
    }

    public boolean contains(String id) {
        return this.userDataMap.containsKey(id);
    }

    public ObjectList<String> getUserList() {
        return this.userList;
    }

}
