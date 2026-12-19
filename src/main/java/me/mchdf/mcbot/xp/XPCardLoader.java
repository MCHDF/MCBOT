package me.mchdf.mcbot.xp;

import me.mchdf.mcbot.xp.card.CardData;
import me.mchdf.mcbot.xp.card.CardTheme;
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
 * 카드에 들어갈 값 중 네트워크 · DB에서 가져와야 하는 것(프로필 사진, 배너, 최근 7일 XP)을 채웁니다.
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
        String displayName = snapshot.name();
        String username = null;
        BufferedImage avatar = null;
        BufferedImage banner = null;

        if (user != null) {
            displayName = member != null ? member.getEffectiveName() : user.getEffectiveName();
            username = user.getName();
            // 움직이는 사진(webp · gif)은 ImageIO가 읽지 못할 수 있어 PNG로 받는다.
            avatar = download(member != null
                    ? member.getEffectiveAvatar(ImageFormat.PNG)
                    : user.getEffectiveAvatar(ImageFormat.PNG), 256, "아바타", snapshot.userId());
            if (snapshot.theme().usesBanner && snapshot.banner()) {
                banner = banner(user);
            }
        }
        int[] recent = snapshot.theme() == CardTheme.WEEKLY ? XPHistory.recent(snapshot.userId()) : null;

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
                XPHistory.today().getDayOfWeek().getValue() - 1
        );
    }

    /** 프로필 배너. 배너가 없거나 가져오지 못하면 null */
    private static @Nullable BufferedImage banner(User user) {
        try {
            User.Profile profile = user.retrieveProfile().submit().get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            ImageProxy banner = profile.getBanner(ImageFormat.PNG);
            return banner == null ? null : download(banner, 1024, "배너", user.getId());
        } catch (Exception e) {
            LOGGER.warn("XP 카드용 프로필을 불러오지 못함: user={} {}", user.getId(), e.toString());
            return null;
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
