package me.mchdf.mcbot.game;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 유저별 미니게임 쿨타임. 만료 시각만 기록하므로 별도 스레드가 필요 없다. */
public class Cooldown {

    private final long durationMillis;
    private final Map<String, Long> expiresAt = new ConcurrentHashMap<>();

    public Cooldown(long durationMillis) {
        this.durationMillis = durationMillis;
    }

    public boolean isActive(String userId) {
        Long expires = expiresAt.get(userId);
        if (expires == null) {
            return false;
        }
        if (expires <= System.currentTimeMillis()) {
            expiresAt.remove(userId, expires);
            return false;
        }
        return true;
    }

    public void start(String userId) {
        expiresAt.put(userId, System.currentTimeMillis() + durationMillis);
    }
}
