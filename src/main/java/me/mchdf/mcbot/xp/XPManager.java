package me.mchdf.mcbot.xp;

import me.mchdf.mcbot.database.query.DsUser;
import me.mchdf.mcbot.users.UserData;
import me.mchdf.mcbot.users.UserDataManager;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.util.Comparator;
import java.util.List;

public class XPManager extends ListenerAdapter {

    /** 순위 순서: 레벨 → XP → ID (같은 값이면 항상 같은 순서가 되도록) */
    private static final Comparator<UserData> RANKING = Comparator
            .comparingInt(UserData::getLevel).reversed()
            .thenComparing(Comparator.comparingInt(UserData::getXP).reversed())
            .thenComparing(UserData::getId);

    /** 다음 레벨까지 필요한 XP */
    public static int requiredXP(int level) {
        return Math.max(1, level) * 300;
    }

    /** 1레벨부터 지금까지 모은 XP 합계 (지난 레벨들의 필요 XP + 현재 XP) */
    public static long totalXP(int level, int xp) {
        long passed = Math.max(1, level) - 1L;
        // 300 × (1 + 2 + … + (level - 1))
        return 150L * passed * (passed + 1) + Math.max(0, xp);
    }

    /** 유저 데이터를 가져오고, 없으면 새로 만들어 DB에도 등록한다. */
    public static UserData userData(User user) {
        UserDataManager manager = UserDataManager.getData();
        if (!manager.contains(user)) {
            manager.addUser(user);
            DsUser.initNewUser(user);
        }
        return manager.fromUser(user);
    }

    /**
     * 현재 레벨 · XP 기준 순위 (1부터). 같은 값인 유저끼리는 같은 순위다.
     * 유저 데이터를 읽으므로 이벤트 스레드에서 부른다.
     */
    public static int rankOf(int level, int xp) {
        int ahead = 0;
        for (UserData other : UserDataManager.getData().getAll()) {
            if (other.getLevel() > level || (other.getLevel() == level && other.getXP() > xp)) {
                ahead++;
            }
        }
        return ahead + 1;
    }

    /**
     * 상위 {@code limit}명 (1위부터). 유저 데이터를 읽으므로 이벤트 스레드에서 부른다.
     */
    public static List<UserData> topUsers(int limit) {
        return UserDataManager.getData().getAll().stream()
                .sorted(RANKING)
                .limit(limit)
                .toList();
    }

    /** 채팅 XP를 지급하고 레벨업을 확인한다. */
    public static void addChatXP(String author_id) {
        UserData userData = UserDataManager.getData().fromUser(author_id);
        if (userData == null) {
            return;
        }
        userData.addXP();
        checkLevelUP(author_id);
    }

    /** XP가 필요량을 넘었으면 레벨을 올린다. XP를 지급하지는 않는다. */
    public static void checkLevelUP(String author_id) {
        UserData userData = UserDataManager.getData().fromUser(author_id);
        if (userData == null) {
            return;
        }
        if (userData.getLevel() < 1) {
            userData.setLevel(1);
        }
        while (requiredXP(userData.getLevel()) <= userData.getXP()) {
            userData.setXP(userData.getXP() - requiredXP(userData.getLevel()));
            userData.addLevel();
        }
    }
}
