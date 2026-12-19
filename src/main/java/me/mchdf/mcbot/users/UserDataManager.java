package me.mchdf.mcbot.users;

import net.dv8tion.jda.api.entities.User;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public class UserDataManager {

    private static UserDataManager userDataManager = null;

    private final HashMap<String, UserData> userDataMap;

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
    }

    public void addUser(User user) {
        addUser(user.getId(), new UserData(user));
    }

    public void initUser(User user) {

    }

    public void removeUser(User user) {
        removeUser(user.getId());
    }

    public void removeUser(String id) {
        this.userDataMap.remove(id);
    }

    public boolean contains(User user) {
        return this.userDataMap.containsKey(user.getId());
    }

    public boolean contains(String id) {
        return this.userDataMap.containsKey(id);
    }

    /** 모든 유저 데이터의 사본 목록 */
    public List<UserData> getAll() {
        return new ArrayList<>(this.userDataMap.values());
    }

    public List<String> getUserList() {
        return new ArrayList<>(this.userDataMap.keySet());
    }

}
