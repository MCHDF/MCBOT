package me.mchdf.mcbot.task;

import me.mchdf.mcbot.database.query.DsUser;
import me.mchdf.mcbot.users.UserData;
import me.mchdf.mcbot.users.UserDataManager;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.exceptions.ErrorResponseException;
import net.dv8tion.jda.api.requests.ErrorResponse;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

/**
 * Discord 계정이 삭제된 유저의 데이터(XP · 카드 설정 · 날짜별 XP 기록)를 지웁니다.
 * <p>
 * 계정이 삭제돼도 봇에는 아무 이벤트가 오지 않으므로, 저장된 유저를 주기적으로 Discord에 조회해 확인합니다.
 * 봇이 켜지고 {@link #FIRST_DELAY_MINUTES}분 뒤에 한 번, 그 뒤로는 {@link #PERIOD_HOURS}시간마다 돕니다.
 * 삭제된 계정이라고 확실히 판단될 때만 지우고, 조회에 실패한 유저는 건드리지 않습니다.
 * 한 번에 지울 유저가 비정상적으로 많으면({@link #maxRemovals}) Discord 쪽 문제일 수 있으므로 아무도 지우지 않습니다.
 */
public class PurgeDeletedUsers {

    private static final Logger LOGGER = LoggerFactory.getLogger(PurgeDeletedUsers.class);
    private static final long FIRST_DELAY_MINUTES = 2;
    private static final long PERIOD_HOURS = 24;
    private static final int TIMEOUT_SECONDS = 15;
    /** 조회가 이만큼 연달아 실패하면 Discord API에 문제가 있는 것으로 보고 이번 주기를 그만둔다. */
    private static final int MAX_FAILURES_IN_A_ROW = 5;

    private enum Check { DELETED, ALIVE, FAILED }

    /** Discord가 삭제된 계정에 붙이는 사용자명: {@code deleted_user_} + 16진수 12자리 */
    private static final Pattern DELETED_NAME = Pattern.compile("deleted_user_[0-9a-f]{12}");

    /** 재접속으로 Ready가 다시 와도 타이머는 하나만 둔다. */
    private static final AtomicBoolean STARTED = new AtomicBoolean();

    public void run(JDA jda) {
        if (!STARTED.compareAndSet(false, true)) {
            return;
        }
        Timer timer = new Timer("purge-deleted-users", true);
        timer.schedule(new TimerTask() {
            @Override
            public void run() {
                try {
                    sweep(jda);
                } catch (Throwable e) {
                    // 여기서 예외가 나가면 타이머가 멈춰 다음 주기가 돌지 않는다.
                    LOGGER.error("삭제된 계정 정리 실패", e);
                }
            }
        }, TimeUnit.MINUTES.toMillis(FIRST_DELAY_MINUTES), TimeUnit.HOURS.toMillis(PERIOD_HOURS));
    }

    /**
     * 삭제된 계정인지. 사용자명만으로는 판단하지 않고, 삭제된 계정은 표시 이름과 프로필 사진도 없다는 점을 함께 본다.
     *
     * @param username   Discord 사용자명
     * @param globalName 표시 이름. 없으면 null
     * @param avatarId   프로필 사진 ID. 없으면 null
     */
    public static boolean isDeleted(@Nullable String username, @Nullable String globalName, @Nullable String avatarId) {
        return username != null && DELETED_NAME.matcher(username).matches() && globalName == null && avatarId == null;
    }

    /**
     * 한 번의 정리에서 지워도 되는 최대 인원: 전체의 10%, 적어도 25명.
     * 평소에는 하루에 한두 명이므로, 이보다 많으면 Discord가 잘못된 응답을 주고 있을 가능성이 크다.
     */
    static int maxRemovals(int total) {
        return Math.max(25, total / 10);
    }

    /** 저장된 유저를 모두 확인해 삭제된 계정의 데이터를 지운다. 유저마다 Discord 조회를 하므로 몇 분 걸릴 수 있다. */
    static void sweep(JDA jda) {
        List<String> ids = UserDataManager.getData().getUserList();
        List<String> deleted = new ArrayList<>();
        int checked = 0;
        int failures = 0;
        for (String id : ids) {
            if (jda.getStatus() != JDA.Status.CONNECTED) {
                // 연결이 끊긴 동안에는 조회가 실패하거나 한없이 밀린다. 다음 주기에 다시 한다.
                break;
            }
            checked++;
            Check check = check(jda, id);
            if (check == Check.FAILED) {
                if (++failures >= MAX_FAILURES_IN_A_ROW) {
                    LOGGER.warn("삭제된 계정 정리: 유저 조회가 {}번 연달아 실패해 이번 주기는 그만둠", failures);
                    break;
                }
                continue;
            }
            failures = 0;
            if (check == Check.DELETED) {
                deleted.add(id);
            }
        }
        if (deleted.size() > maxRemovals(ids.size())) {
            LOGGER.warn("삭제된 계정 정리: {}명 중 {}명이 삭제된 계정으로 나와 아무도 지우지 않음 (직접 확인 필요): {}",
                    checked, deleted.size(), deleted);
            return;
        }

        int removed = 0;
        for (String id : deleted) {
            UserData data = UserDataManager.getData().fromUser(id);
            if (data == null || !DsUser.removeUser(id)) {
                continue;
            }
            UserDataManager.getData().removeUser(id);
            removed++;
            LOGGER.info("삭제된 계정의 데이터를 지움: user={} name={} level={} xp={}",
                    id, data.getName(), data.getLevel(), data.getXP());
        }
        LOGGER.info("삭제된 계정 정리: {}명 확인, {}명 삭제", checked, removed);
    }

    /** Discord에 조회해 삭제된 계정인지 본다. */
    private static Check check(JDA jda, String userId) {
        CompletableFuture<User> request = null;
        try {
            request = jda.retrieveUserById(userId).submit();
            User user = request.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            return isDeleted(user.getName(), user.getGlobalName(), user.getAvatarId()) ? Check.DELETED : Check.ALIVE;
        } catch (Exception e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            // 계정 자체가 Discord에 없다는 응답이면 삭제된 것으로 본다.
            if (cause instanceof ErrorResponseException response && response.getErrorResponse() == ErrorResponse.UNKNOWN_USER) {
                return Check.DELETED;
            }
            // 시간이 지난 요청이 대기열에 쌓이지 않도록 취소한다.
            if (request != null) {
                request.cancel(true);
            }
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            LOGGER.warn("삭제된 계정 확인용 유저 조회 실패: user={} {}", userId, e.toString());
            return Check.FAILED;
        }
    }
}
