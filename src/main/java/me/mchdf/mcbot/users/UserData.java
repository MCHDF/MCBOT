package me.mchdf.mcbot.users;

import net.dv8tion.jda.api.entities.User;

import java.security.SecureRandom;

import me.mchdf.mcbot.xp.XPHistory;
import me.mchdf.mcbot.xp.card.CardTheme;

public class UserData {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final String id;
    // 이름 · XP · 레벨은 이벤트 스레드에서만 바꾸지만 관리 홈페이지(대시보드 API 스레드)에서도 읽고,
    // 카드 설정은 양쪽에서 읽고 쓰므로 바꾼 값이 다른 스레드에 바로 보이게 한다.
    private volatile String name;
    private volatile int xp;
    private volatile int level;
    private volatile CardTheme cardTheme = CardTheme.DEFAULT;
    private volatile int cardAccent;
    private volatile boolean cardBanner = true;

    public UserData(User user) {
        this.id = user.getId();
        this.name = user.getName();
        // DB 기본값(level 1, xp 0)과 맞춘다. level이 0이면 필요 XP가 0이 되어 계산이 깨진다.
        this.xp = 0;
        this.level = 1;
    }

    public UserData(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getXP() {
        return xp;
    }

    public void setXP(int xp) {
        this.xp = xp;
    }

    public void removeXP(int xp) {
        this.xp -= xp;
    }

    public void addXP() {
        addXP(RANDOM.nextInt(3, 5));
    }

    /** XP를 더하고, 얻은 만큼 일별 기록에도 남긴다. */
    public void addXP(int xp) {
        this.xp += xp;
        XPHistory.record(id, xp);
    }

    public int getLevel() {
        return level;
    }

    public void setLevel(int level) {
        this.level = level;
    }

    public void addLevel() {
        this.level += 1;
    }

    public void removeLevel() {
        this.level -= 1;
    }

    /** XP 카드 테마 */
    public CardTheme getCardTheme() {
        return cardTheme;
    }

    /** XP 카드 강조 색 번호 (테마가 가진 색 중 몇 번째인지) */
    public int getCardAccent() {
        return cardAccent;
    }

    /** 프로필 배너를 카드 배경으로 쓸지 (배너를 쓰는 테마에서만 의미가 있음). false면 단색 */
    public boolean isCardBanner() {
        return cardBanner;
    }

    public void setCardBanner(boolean cardBanner) {
        this.cardBanner = cardBanner;
    }

    public void setCard(CardTheme theme, int accent) {
        this.cardTheme = theme == null ? CardTheme.DEFAULT : theme;
        this.cardAccent = this.cardTheme.validAccent(accent);
    }
}
