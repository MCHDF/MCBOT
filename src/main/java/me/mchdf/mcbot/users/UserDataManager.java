package me.mchdf.mcbot.users;

import net.dv8tion.jda.api.entities.User;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class UserDataManager {

    private static UserDataManager userDataManager = null;

    /** 삭제된 계정 정리({@code PurgeDeletedUsers})가 다른 스레드에서 유저를 빼므로 동시 접근에 안전한 맵을 쓴다. */
    private final Map<String, UserData> userDataMap;

    private UserDataManager() {
        this.userDataMap = new ConcurrentHashMap<>();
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

    /**
     * 아직 없는 유저면 새로 넣습니다. 여러 스레드(이벤트 · 대시보드 API)가 같은 유저를 동시에 넣어도
     * 한 번만 들어가고, 먼저 들어간 데이터가 덮어써지지 않습니다.
     *
     * @return 이번에 새로 넣었으면 true (DB 등록은 true를 받은 쪽만 합니다)
     */
    public boolean register(User user) {
        return this.userDataMap.putIfAbsent(user.getId(), new UserData(user)) == null;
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
