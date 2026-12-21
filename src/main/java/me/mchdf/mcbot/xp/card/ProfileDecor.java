package me.mchdf.mcbot.xp.card;

import me.mchdf.mcbot.xp.card.CardFonts.Family;
import org.jetbrains.annotations.Nullable;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * 유저가 Discord 프로필에 건 꾸미기. "프로필" 테마만 씁니다.
 * 그림은 여러 카드가 함께 쓰므로(같은 장식을 건 유저끼리 공유) 고치면 안 됩니다.
 *
 * @param avatarDecoration 아바타 장식 (정사각형, 아바타의 1.2배 크기로 겹침). 없으면 null
 * @param nameplate        이름표 그림 (가로로 긴 띠, 그림은 오른쪽 끝). 없으면 null
 * @param nameStyle        표시 이름 스타일. 없으면 null
 * @param decorationFrames 움직이는 아바타 장식의 장면들. 장식이 움직이지 않거나 정지 카드만 그릴 때는 null
 * @param nameplateFrames  움직이는 이름표의 장면들. 받지 못했거나 정지 카드만 그릴 때는 null
 */
public record ProfileDecor(
        @Nullable BufferedImage avatarDecoration,
        @Nullable BufferedImage nameplate,
        @Nullable NameStyle nameStyle,
        @Nullable Animation decorationFrames,
        @Nullable Animation nameplateFrames
) {

    /** 카드에서 아바타 장식을 그리는 크기(px). 움직이는 장식의 장면은 이 크기로 줄여서 들고 있습니다. */
    public static final int DECORATION_PIXELS = 140;

    /** 움직이지 않는 꾸미기 */
    public ProfileDecor(@Nullable BufferedImage avatarDecoration, @Nullable BufferedImage nameplate, @Nullable NameStyle nameStyle) {
        this(avatarDecoration, nameplate, nameStyle, null, null);
    }

    /** 움직이는 것이 하나라도 있는지 */
    public boolean isAnimated() {
        return decorationFrames != null || nameplateFrames != null;
    }

    /**
     * 움직이는 그림.
     *
     * @param frames   장면들 (2개 이상, 같은 크기)
     * @param delaysMs 장면마다 보여 주는 시간
     */
    public record Animation(List<BufferedImage> frames, int[] delaysMs) {

        public Animation {
            frames = List.copyOf(frames);
            if (frames.size() < 2 || frames.size() != delaysMs.length) {
                throw new IllegalArgumentException("장면은 2개 이상이고 시간과 개수가 같아야 함");
            }
        }

        /** 한 바퀴 도는 시간 (ms) */
        public int totalMs() {
            int total = 0;
            for (int delay : delaysMs) {
                total += Math.max(1, delay);
            }
            return total;
        }

        /** 시작한 지 {@code timeMs}가 지났을 때 보이는 장면 (끝나면 처음부터 다시 돈다) */
        public BufferedImage at(int timeMs) {
            int time = Math.floorMod(timeMs, totalMs());
            for (int i = 0; i < delaysMs.length; i++) {
                time -= Math.max(1, delaysMs[i]);
                if (time < 0) {
                    return frames.get(i);
                }
            }
            return frames.get(frames.size() - 1);
        }
    }

    /** 시작한 지 {@code timeMs}가 지났을 때의 꾸미기: 움직이는 그림을 그 순간의 장면으로 바꿉니다 (움직이는 카드의 한 장면을 그릴 때) */
    public ProfileDecor at(int timeMs) {
        return new ProfileDecor(
                decorationFrames == null ? avatarDecoration : decorationFrames.at(timeMs),
                nameplateFrames == null ? nameplate : nameplateFrames.at(timeMs),
                nameStyle, decorationFrames, nameplateFrames);
    }

    /** 그릴 것이 하나도 없는지 */
    public boolean isEmpty() {
        return avatarDecoration == null && nameplate == null && nameStyle == null;
    }

    /**
     * Discord의 표시 이름 스타일 ({@code display_name_styles}).
     *
     * @param fontId   글꼴 번호. {@link #family()} 참고
     * @param effectId 효과 번호 (1 단색, 2 그라데이션, 3 네온, 4 툰, 5 팝, 6 글로우, 7 프리즘, 8 구미)
     * @param colors   효과에 쓰는 색 (1 ~ 5개). 비어 있을 수 있습니다.
     */
    public record NameStyle(int fontId, int effectId, List<Color> colors) {

        public NameStyle {
            colors = List.copyOf(colors);
        }

        /**
         * 글꼴 번호에 맞는 글꼴. 기본 글꼴(11)이거나, 모르는 번호이거나,
         * 자유롭게 넣을 수 없는 글꼴(5 Compagnon, 7 Néo-Castel, 9 Ribes)이면 null (카드의 기본 글꼴로 그림)
         */
        public @Nullable Family family() {
            return switch (fontId) {
                case 1 -> Family.BANGERS;
                case 2 -> Family.BIORHYME;
                case 3 -> Family.CHERRY_BOMB;
                case 4 -> Family.CHICLE;
                case 6 -> Family.MUSEO_MODERNO;
                case 8 -> Family.PIXELIFY;
                case 10 -> Family.SINISTRE;
                case 12 -> Family.ZILLA_SLAB;
                case 13 -> Family.PLAYPEN;
                case 14 -> Family.ORBITRON;
                case 15 -> Family.NEW_ROCKER;
                case 16 -> Family.KALAM;
                default -> null;
            };
        }

        /**
         * 색을 여러 개 이어 칠하는 효과인지 (그라데이션 · 글로우 · 프리즘 · 구미).
         * 나머지 효과(단색 · 네온 · 툰 · 팝)는 첫 번째 색만 씁니다. 후광 · 테두리 · 그림자는 그리지 않습니다.
         */
        public boolean isGradient() {
            return colors.size() > 1 && (effectId == 2 || effectId >= 6 && effectId <= 8);
        }
    }
}
