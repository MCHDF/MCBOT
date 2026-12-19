package me.mchdf.mcbot.task;

import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.users.UserData;
import me.mchdf.mcbot.users.UserDataManager;
import me.mchdf.mcbot.xp.XPHistory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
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

    /**
     * 메모리의 모든 유저 데이터를 DB에 저장한다.
     * 연결을 한 번만 얻어서 쓰므로, DB가 응답하지 않아도 연결 대기(최대 30초)는 한 번으로 끝난다.
     *
     * @return 실제로 저장한 유저 수
     */
    public int saveAll() {
        int count = 0;
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("UPDATE users SET name=?, level=?, xp=? WHERE id=?")
        ) {
            for (String id : UserDataManager.getData().getUserList()) {
                UserData data = UserDataManager.getData().fromUser(id);
                if (data == null) {
                    continue;
                }
                try {
                    statement.setString(1, data.getName());
                    statement.setInt(2, data.getLevel());
                    statement.setInt(3, data.getXP());
                    statement.setString(4, data.getId());
                    statement.executeUpdate();
                    count++;
                } catch (SQLException e) {
                    e.printStackTrace();
                    // 한 유저의 값 문제라면 나머지는 계속 저장한다.
                    // 연결 자체가 끊겼다면 남은 유저도 같은 이유로 실패하므로 멈춘다. 다음 주기에 다시 저장된다.
                    if (!connection.isValid(2)) {
                        break;
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        // 날짜별 획득 XP도 같은 주기로 저장한다.
        XPHistory.flush();
        return count;
    }
}
