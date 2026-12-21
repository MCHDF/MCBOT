package me.mchdf.mcbot.xp.card;

import java.awt.Font;
import java.awt.font.TextAttribute;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * XP 카드에 쓰는 글꼴. jar 안의 {@code /fonts/xp/*.ttf}를 읽습니다.
 * <p>
 * 서버에 설치된 글꼴에 기대지 않으려고 글꼴을 같이 넣었습니다(모두 SIL OFL 1.1).
 * 라틴 글꼴에는 한글이 없으므로, 글자마다 어떤 글꼴로 그릴지는 {@link CardText}가 고릅니다.
 */
public final class CardFonts {

    public enum Family {
        /** Inter: 본문용 산세리프 */
        INTER("inter", 400, 600, 700, 800),
        /** Space Grotesk: 큰 숫자와 제목 */
        GROTESK("space-grotesk", 500, 700),
        /** JetBrains Mono: 고정폭 */
        MONO("jetbrains-mono", 500, 700, 800),
        /** Noto Sans KR: 한글. 다른 글꼴에 없는 글자를 대신 그립니다. */
        KR("noto-sans-kr", 500, 700, 900),

        // 아래는 Discord 표시 이름 스타일의 글꼴 (ProfileDecor.NameStyle). 굵기는 하나씩만 넣었습니다.
        BANGERS("bangers", 400),
        BIORHYME("biorhyme", 700),
        CHERRY_BOMB("cherry-bomb-one", 400),
        CHICLE("chicle", 400),
        MUSEO_MODERNO("museomoderno", 700),
        PIXELIFY("pixelify-sans", 700),
        SINISTRE("sinistre", 700),
        ZILLA_SLAB("zilla-slab", 700),
        PLAYPEN("playpen-sans", 700),
        ORBITRON("orbitron", 700),
        NEW_ROCKER("new-rocker", 400),
        KALAM("kalam", 700);

        private final String file;
        private final int[] weights;

        Family(String file, int... weights) {
            this.file = file;
            this.weights = weights;
        }

        /** 요청한 굵기와 가장 가까운, 실제로 들어 있는 굵기. 같은 거리면 굵은 쪽을 고릅니다. */
        int nearestWeight(int weight) {
            int best = weights[0];
            for (int candidate : weights) {
                if (Math.abs(candidate - weight) <= Math.abs(best - weight)) {
                    best = candidate;
                }
            }
            return best;
        }
    }

    private static final Map<String, Font> BASE = new ConcurrentHashMap<>();
    private static final Map<String, Font> DERIVED = new ConcurrentHashMap<>();

    private CardFonts() {
    }

    /**
     * @param weight   CSS 굵기(400~900). 들어 있는 굵기 중 가장 가까운 것을 씁니다.
     * @param size     px
     * @param tracking 자간(em 단위, CSS letter-spacing과 같음). 0이면 없음
     */
    public static Font font(Family family, int weight, float size, float tracking) {
        int actual = family.nearestWeight(weight);
        String key = family.file + "-" + actual + "@" + size + "/" + tracking;
        return DERIVED.computeIfAbsent(key, k -> {
            Font font = base(family, actual, weight).deriveFont(size);
            return font.deriveFont(Map.of(
                    TextAttribute.KERNING, TextAttribute.KERNING_ON,
                    TextAttribute.TRACKING, tracking));
        });
    }

    /** 어떤 글꼴에도 없는 글자(이모지 · 다른 문자권)를 위한 시스템 글꼴 */
    public static Font system(int weight, float size) {
        return new Font(Font.SANS_SERIF, weight >= 600 ? Font.BOLD : Font.PLAIN, 1).deriveFont(size);
    }

    private static Font base(Family family, int actualWeight, int requestedWeight) {
        String name = family.file + "-" + actualWeight;
        return BASE.computeIfAbsent(name, k -> {
            try (InputStream in = CardFonts.class.getResourceAsStream("/fonts/xp/" + name + ".ttf")) {
                if (in != null) {
                    return Font.createFont(Font.TRUETYPE_FONT, in);
                }
            } catch (Exception ignored) {
                // 아래에서 시스템 글꼴로 대신한다.
            }
            return system(requestedWeight, 1f);
        });
    }
}
