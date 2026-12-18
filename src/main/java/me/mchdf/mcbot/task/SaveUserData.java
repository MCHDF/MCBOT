package me.mchdf.mcbot.task;

import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.users.UserData;
import me.mchdf.mcbot.users.UserDataManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.atomic.AtomicBoolean;

public class SaveUserData {

    private static final AtomicBoolean SHUTDOWN_HOOK_REGISTERED = new AtomicBoolean();

    public void run() {
        Timer timer = new Timer(true);
        TimerTask timerTask = new TimerTask() {
            @Override
            public void run() {
                saveAll();
            }
        };
        timer.schedule(timerTask, 1000L, 60000L);

        // 주기 저장 사이에 쌓인 XP가 종료 때 사라지지 않도록, 프로세스가 끝날 때 한 번 더 저장한다.
        // (Ctrl+C나 kill 같은 정상 종료에서만 실행된다. kill -9나 전원 차단에서는 실행되지 않는다.)
        if (SHUTDOWN_HOOK_REGISTERED.compareAndSet(false, true)) {
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                int saved = saveAll();
                System.out.println("종료 전 유저 데이터 저장: " + saved + "명");
            }, "save-user-data-on-shutdown"));
        }
    }

    /** 메모리의 모든 유저 데이터를 DB에 저장한다. @return 저장을 시도한 유저 수 */
    public int saveAll() {
        int count = 0;
        try {
            for (String id : UserDataManager.getData().getUserList()) {
                UserData data = UserDataManager.getData().fromUser(id);
                if (data != null) {
                    saveUserData(data);
                    count++;
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return count;
    }

    public void saveUserData(UserData data) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("UPDATE users SET name=?, level=?, xp=? WHERE id=?")
        ) {
            statement.setString(1, data.getName());
            statement.setInt(2, data.getLevel());
            statement.setInt(3, data.getXP());
            statement.setString(4, data.getId());
            statement.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
