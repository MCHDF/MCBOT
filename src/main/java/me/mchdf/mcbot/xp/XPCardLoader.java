package me.mchdf.mcbot.xp;

import me.mchdf.mcbot.xp.card.CardData;
import me.mchdf.mcbot.xp.card.CardTheme;
import me.mchdf.mcbot.xp.card.ProfileDecor;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.utils.ImageFormat;
import net.dv8tion.jda.api.utils.ImageProxy;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;

/**
 * 카드에 들어갈 값 중 네트워크 · DB에서 가져와야 하는 것(프로필 사진, 배너, 프로필 꾸미기, 최근 7일 XP)을 채웁니다.
 * 몇 초가 걸릴 수 있으므로 이벤트 스레드 밖에서 부릅니다.
 */
public final class XPCardLoader {

    private static final Logger LOGGER = LoggerFactory.getLogger(XPCardLoader.class);
    private static final int TIMEOUT_SECONDS = 5;

    /**
     * 이벤트 스레드에서 읽어 둔 유저 값. 유저 데이터는 스레드에 안전하지 않으므로 값만 복사해 넘깁니다.
     *
     * @param name   DB에 저장된 사용자명 (Discord에서 유저를 찾지 못했을 때 표시)
     * @param banner 프로필 배너를 배경으로 쓸지 (배너를 쓰는 테마에서만 의미가 있음)
     */
    public record Snapshot(String userId, String name, int level, int xp, int rank, CardTheme theme, int accent, boolean banner) {

        public Snapshot withCard(CardTheme newTheme, int newAccent, boolean newBanner) {
            return new Snapshot(userId, name, level, xp, rank, newTheme, newTheme.validAccent(newAccent), newBanner);
        }
    }

    private XPCardLoader() {
    }

    /**
     * @param user   Discord 유저. 찾지 못했으면 null (이름만으로 그립니다)
     * @param member 서버 안에서 부른 경우의 멤버 (서버 별명 · 서버 프로필 사진을 우선). 없으면 null
     */
    public static CardData load(Snapshot snapshot, @Nullable User user, @Nullable Member member) {
        return load(snapshot, user, member, false);
    }

    /**
     * @param animated 움직이는 카드를 만들 것인지. true면 움직이는 프로필 꾸미기의 장면들도 받습니다 (더 오래 걸리고 메모리를 더 씀)
     */
    public static CardData load(Snapshot snapshot, @Nullable User user, @Nullable Member member, boolean animated) {
        BufferedImage avatar = null;
        BufferedImage banner = null;
        if (user != null) {
            avatar = avatar(user, member);
            if (snapshot.theme().usesBanner && snapshot.banner()) {
                banner = banner(user);
            }
        }
        return build(snapshot, user, member, avatar, banner, animated);
    }

    /**
     * 이미 받아 둔 프로필 사진 · 배너로 카드 값을 만듭니다.
     * 같은 유저의 카드를 테마만 바꿔 여러 번 그릴 때(관리 홈페이지의 미리보기) 사진을 매번 다시 받지 않기 위한 것입니다.
     *
     * @param banner 받아 둔 배너. 테마가 배너를 쓰지 않거나 배경이 단색이면 무시합니다.
     */
    public static CardData load(Snapshot snapshot, @Nullable User user, @Nullable BufferedImage avatar, @Nullable BufferedImage banner) {
        boolean wantsBanner = snapshot.theme().usesBanner && snapshot.banner();
        return build(snapshot, user, null, avatar, wantsBanner ? banner : null, false);
    }

    private static CardData build(Snapshot snapshot, @Nullable User user, @Nullable Member member,
                                  @Nullable BufferedImage avatar, @Nullable BufferedImage banner, boolean animated) {
        String displayName = snapshot.name();
        String username = null;
        if (user != null) {
            displayName = member != null ? member.getEffectiveName() : user.getEffectiveName();
            username = user.getName();
        }
        int[] recent = snapshot.theme() == CardTheme.WEEKLY ? XPHistory.recent(snapshot.userId()) : null;
        ProfileDecor decor = user != null && snapshot.theme().usesProfile ? ProfileDecorLoader.load(user, animated) : null;

        return new CardData(
                displayName == null || displayName.isBlank() ? "알 수 없는 유저" : displayName,
                username,
                snapshot.level(),
                snapshot.xp(),
                XPManager.requiredXP(snapshot.level()),
                snapshot.rank(),
                snapshot.theme().accent(snapshot.accent()),
                avatar,
                banner,
                recent,
                XPHistory.today().getDayOfWeek().getValue() - 1,
                decor
        );
    }

    /**
     * 프로필 사진. 가져오지 못하면 null
     *
     * @param member 서버 안에서 부른 경우의 멤버 (서버 프로필 사진을 우선). 없으면 null
     */
    public static @Nullable BufferedImage avatar(User user, @Nullable Member member) {
        // 움직이는 사진(webp · gif)은 ImageIO가 읽지 못할 수 있어 PNG로 받는다.
        return download(member != null
                ? member.getEffectiveAvatar(ImageFormat.PNG)
                : user.getEffectiveAvatar(ImageFormat.PNG), 256, "아바타", user.getId());
    }

    /** 프로필 배너. 배너가 없거나 가져오지 못하면 null */
    public static @Nullable BufferedImage banner(User user) {
        try {
            return loadBanner(user);
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            LOGGER.warn("XP 카드용 배너를 불러오지 못함: user={} {}", user.getId(), e.toString());
            return null;
        }
    }

    /**
     * 프로필 배너. 배너가 없으면 null이고, 가져오지 못하면 예외를 던집니다.
     * "없음"과 "실패"를 구분해야 하는 곳(받은 결과를 기억해 두는 미리보기)에서 씁니다.
     */
    public static @Nullable BufferedImage loadBanner(User user) throws Exception {
        User.Profile profile = user.retrieveProfile().submit().get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        ImageProxy banner = profile.getBanner(ImageFormat.PNG);
        if (banner == null) {
            return null;
        }
        try (InputStream in = banner.download(1024).get(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            BufferedImage image = ImageIO.read(in);
            if (image == null) {
                throw new java.io.IOException("배너 그림을 읽을 수 없음");
            }
            return image;
        }
    }

    private static @Nullable BufferedImage download(ImageProxy image, int size, String what, String userId) {
        try (InputStream in = image.download(size).get(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            return ImageIO.read(in);
        } catch (Exception e) {
            LOGGER.warn("XP 카드용 {}를 불러오지 못함: user={} {}", what, userId, e.toString());
            return null;
        }
    }
}
