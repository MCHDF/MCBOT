package me.mchdf.mcbot.xp.card;

import me.mchdf.mcbot.xp.card.theme.BoardingCard;
import me.mchdf.mcbot.xp.card.theme.BoldCard;
import me.mchdf.mcbot.xp.card.theme.DarkCard;
import me.mchdf.mcbot.xp.card.theme.GaugeCard;
import me.mchdf.mcbot.xp.card.theme.HeroCard;
import me.mchdf.mcbot.xp.card.theme.MonoCard;
import me.mchdf.mcbot.xp.card.theme.ProfileCard;
import me.mchdf.mcbot.xp.card.theme.RingCard;
import me.mchdf.mcbot.xp.card.theme.SceneCard;
import me.mchdf.mcbot.xp.card.theme.TrackCard;
import me.mchdf.mcbot.xp.card.theme.WeeklyCard;
import org.jetbrains.annotations.Nullable;

import java.awt.Color;
import java.util.List;

/**
 * 유저가 고를 수 있는 XP 카드 테마.
 * <p>
 * {@link #key}는 DB({@code users.xp_card_theme})와 버튼 ID에 들어가므로 바꾸면 안 됩니다.
 * 강조 색은 테마마다 어울리는 것 4개만 고를 수 있습니다. 첫 번째가 기본값입니다.
 */
public enum CardTheme {

    DARK("dark", "미니멀 다크", "어두운 바탕에 진행 막대 하나", 24, new DarkCard(),
            "#8C9BFF", "#5EE6B0", "#FFB86B", "#FF8FB1"),
    BOLD("bold", "볼드 블록", "프로필 배너를 흐리게 깔고 큰 레벨 숫자", 24, new BoldCard(),
            "#D4F53C", "#FFD43B", "#7CF2E0", "#FFB3C7"),
    MONO("mono", "모노 라인", "고정폭 글꼴과 칸 나눔 막대", 0, new MonoCard(),
            "#161616", "#2F5BEA", "#E4572E", "#1F8A5B"),
    RING("ring", "링 프로그레스", "프로필 사진을 감싸는 원형 진행도", 24, new RingCard(),
            "#4FD1C5", "#8C9BFF", "#FFC857", "#FF7A90"),
    HERO("hero", "랭크 히어로", "순위를 가장 크게", 24, new HeroCard(),
            "#5B3DF5", "#C2361A", "#0B7A5C", "#1F4FD1"),
    GAUGE("gauge", "풀 게이지", "카드 전체가 진행 막대", 24, new GaugeCard(),
            "#FFB86B", "#8C9BFF", "#5EE6B0", "#FF8FB1"),
    SCENE("scene", "일러스트 등반", "밤 산길을 따라 정상까지", 24, new SceneCard(),
            "#FFB86B", "#7BE0A4", "#FF9EB5", "#8CC8FF"),
    WEEKLY("weekly", "주간 활동", "최근 7일 동안 얻은 XP 그래프", 24, new WeeklyCard(),
            "#7BE0A4", "#FFC857", "#8CC8FF", "#FF9EB5"),
    TRACK("track", "마일스톤 트랙", "밝은 바탕에 눈금 있는 트랙", 24, new TrackCard(),
            "#2F5BEA", "#C2361A", "#0B7A5C", "#7A3FD1"),
    BOARDING("boarding", "보딩 패스", "다음 레벨로 가는 탑승권", 24, new BoardingCard(),
            "#1F4FD1", "#C2361A", "#0B7A5C", "#5B3DF5"),
    PROFILE("profile", "프로필 꾸미기", "Discord 아바타 장식 · 이름표 · 이름 스타일을 그대로", 24, new ProfileCard(),
            "#8C9BFF", "#5EE6B0", "#FFB86B", "#FF8FB1");

    public static final CardTheme DEFAULT = DARK;

    /** DB · 버튼 ID에 쓰는 이름 */
    public final String key;
    /** 선택 메뉴에 보이는 이름 */
    public final String label;
    public final String description;
    /** 카드 모서리 반지름 (px) */
    public final int radius;
    /** 프로필 배너를 배경으로 쓸 수 있는 테마인지 */
    public final boolean usesBanner;
    /** Discord 프로필 꾸미기({@link ProfileDecor})를 그리는 테마인지 */
    public final boolean usesProfile;
    final CardPainter painter;
    private final List<Color> accents;

    CardTheme(String key, String label, String description, int radius, CardPainter painter, String... accents) {
        this.key = key;
        this.label = label;
        this.description = description;
        this.radius = radius;
        this.painter = painter;
        this.usesBanner = "bold".equals(key) || "profile".equals(key);
        this.usesProfile = "profile".equals(key);
        this.accents = List.of(accents).stream().map(Color::decode).toList();
    }

    /** 저장된 이름으로 테마를 찾습니다. 모르는 이름 · null이면 기본 테마 */
    public static CardTheme fromKey(@Nullable String key) {
        for (CardTheme theme : values()) {
            if (theme.key.equals(key)) {
                return theme;
            }
        }
        return DEFAULT;
    }

    public int accentCount() {
        return accents.size();
    }

    /** {@code index}번째 강조 색. 범위를 벗어나면 기본 색(0번) */
    public Color accent(int index) {
        return accents.get(validAccent(index));
    }

    /** 범위를 벗어난 색 번호를 0으로 돌립니다. */
    public int validAccent(int index) {
        return index >= 0 && index < accents.size() ? index : 0;
    }
}
