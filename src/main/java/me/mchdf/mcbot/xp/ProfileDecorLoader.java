package me.mchdf.mcbot.xp;

import me.mchdf.mcbot.xp.card.Apng;
import me.mchdf.mcbot.xp.card.CardDraw;
import me.mchdf.mcbot.xp.card.ProfileDecor;
import me.mchdf.mcbot.xp.card.ProfileDecor.Animation;
import me.mchdf.mcbot.xp.card.ProfileDecor.NameStyle;
import me.mchdf.mcbot.xp.card.VideoFrames;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.requests.Route;
import net.dv8tion.jda.api.utils.ImageProxy;
import net.dv8tion.jda.api.utils.data.DataArray;
import net.dv8tion.jda.api.utils.data.DataObject;
import net.dv8tion.jda.internal.requests.RestActionImpl;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * 유저가 Discord 프로필에 건 꾸미기(아바타 장식 · 이름표 · 이름 스타일)를 가져옵니다.
 * <p>
 * JDA 6.8에는 이 값들을 꺼내는 메서드가 없어서 {@code GET /users/{id}} 응답을 직접 읽습니다.
 * 요청은 JDA를 거치므로 인증과 요청 제한은 JDA가 처리합니다.
 * 몇 초가 걸릴 수 있으므로 이벤트 스레드 밖에서 부릅니다.
 */
public final class ProfileDecorLoader {

    private static final Logger LOGGER = LoggerFactory.getLogger(ProfileDecorLoader.class);
    private static final int TIMEOUT_SECONDS = 5;
    private static final String CDN = "https://cdn.discordapp.com/";

    /** 같은 유저의 카드를 잇달아 그릴 때(테마 미리보기) Discord에 다시 묻지 않는 시간 */
    private static final long USER_CACHE_MS = 60 * 1000L;
    private static final int USER_CACHE_SIZE = 500;
    /** 장식 그림은 여러 유저가 같은 것을 쓰고 바뀌지 않으므로 받아 둔다. */
    private static final int IMAGE_CACHE_SIZE = 64;
    /** 움직이는 장식은 하나에 5MB, 이름표는 9MB쯤 들어서 조금만 받아 둔다. */
    private static final int ANIMATION_CACHE_SIZE = 12;
    private static final int MAX_ANIMATION_BYTES = 8 * 1024 * 1024;

    /**
     * 유저 정보에서 읽은 꾸미기. 그림은 아직 받지 않은 상태입니다.
     *
     * @param decorationAsset 아바타 장식 ID. 없으면 null
     * @param nameplateAsset  이름표 경로 ("nameplates/…/"). 없으면 null
     */
    record Described(@Nullable String decorationAsset, @Nullable String nameplateAsset, @Nullable NameStyle nameStyle) {
    }

    private record CachedUser(long at, Described described) {
    }

    private static final Map<Long, CachedUser> USERS = new ConcurrentHashMap<>();
    private static final Map<String, BufferedImage> IMAGES = new ConcurrentHashMap<>();
    private static final Map<String, Animation> ANIMATIONS = new ConcurrentHashMap<>();
    /** 움직이는 그림을 받거나 풀지 못한 주소와 그 시각. 잠시 동안은 다시 시도하지 않는다 (카드마다 몇 MB를 다시 받지 않도록). */
    private static final Map<String, Long> FAILED_ANIMATIONS = new ConcurrentHashMap<>();
    private static final long FAILED_RETRY_MS = 5 * 60 * 1000L;

    private ProfileDecorLoader() {
    }

    /**
     * 유저의 프로필 꾸미기. 꾸미기가 없거나 가져오지 못하면 null (카드는 꾸미기 없이 그려집니다)
     *
     * @param animated 아바타 장식이 움직이는 것이면 그 장면들도 받을지
     */
    public static @Nullable ProfileDecor load(User user, boolean animated) {
        Described described = describe(user);
        if (described == null) {
            return null;
        }
        BufferedImage decoration = described.decorationAsset() == null ? null
                : image(CDN + "avatar-decoration-presets/" + described.decorationAsset() + ".png?size=240&passthrough=false", user);
        BufferedImage nameplate = described.nameplateAsset() == null ? null
                : image(CDN + "assets/collectibles/" + described.nameplateAsset() + "static.png", user);
        // 움직이는 장식은 ID가 "a_"로 시작한다. 장면을 받지 못하면 정지 그림만으로 그린다.
        Animation frames = animated && decoration != null && described.decorationAsset().startsWith("a_")
                ? animation(CDN + "avatar-decoration-presets/" + described.decorationAsset() + ".png?size=240&passthrough=true", user)
                : null;
        // 이름표의 움직이는 버전은 동영상으로만 온다. 풀지 못하면(ffmpeg 없음 등) 정지 그림만으로 그린다.
        Animation nameplateFrames = animated && nameplate != null
                ? video(CDN + "assets/collectibles/" + described.nameplateAsset() + "asset.webm", nameplate, user)
                : null;
        ProfileDecor decor = new ProfileDecor(decoration, nameplate, described.nameStyle(), frames, nameplateFrames);
        return decor.isEmpty() ? null : decor;
    }

    private static @Nullable Described describe(User user) {
        long now = System.currentTimeMillis();
        CachedUser cached = USERS.get(user.getIdLong());
        if (cached != null && now - cached.at() <= USER_CACHE_MS) {
            return cached.described();
        }
        try {
            Route.CompiledRoute route = Route.Users.GET_USER.compile(user.getId());
            DataObject json = new RestActionImpl<DataObject>(user.getJDA(), route, (response, request) -> response.getObject())
                    .submit().get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            Described described = parse(json);
            if (USERS.size() >= USER_CACHE_SIZE) {
                USERS.values().removeIf(entry -> now - entry.at() > USER_CACHE_MS);
                if (USERS.size() >= USER_CACHE_SIZE) {
                    USERS.clear();
                }
            }
            USERS.put(user.getIdLong(), new CachedUser(now, described));
            return described;
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            LOGGER.warn("XP 카드용 프로필 꾸미기를 불러오지 못함: user={} {}", user.getId(), e.toString());
            return null;
        }
    }

    /** 유저 정보(JSON)에서 꾸미기를 읽습니다. 모양이 예상과 다른 항목은 없는 것으로 봅니다. */
    static Described parse(DataObject user) {
        String decoration = user.optObject("avatar_decoration_data")
                .map(data -> asset(data.getString("asset", null), false))
                .orElse(null);
        String nameplate = user.optObject("collectibles")
                .flatMap(collectibles -> collectibles.optObject("nameplate"))
                .map(data -> asset(data.getString("asset", null), true))
                .orElse(null);
        NameStyle nameStyle = user.optObject("display_name_styles").map(ProfileDecorLoader::nameStyle).orElse(null);
        return new Described(decoration, nameplate, nameStyle);
    }

    /**
     * CDN 주소에 그대로 붙일 수 있는 값만 받습니다 (영문 · 숫자 · 밑줄 · 하이픈, 이름표는 "/"로 나뉜 경로).
     * 이름표 경로는 "/"로 끝나도록 맞춥니다.
     */
    private static @Nullable String asset(@Nullable String value, boolean path) {
        if (value == null || value.isEmpty() || value.length() > 200) {
            return null;
        }
        if (!value.matches(path ? "[A-Za-z0-9_-]+(/[A-Za-z0-9_-]+)*/?" : "[A-Za-z0-9_-]+")) {
            return null;
        }
        return path && !value.endsWith("/") ? value + "/" : value;
    }

    private static @Nullable NameStyle nameStyle(DataObject style) {
        List<Color> colors = new ArrayList<>();
        DataArray array = style.optArray("colors").orElse(null);
        if (array != null) {
            for (int i = 0; i < array.length() && colors.size() < 5; i++) {
                colors.add(new Color(array.getInt(i, 0xFFFFFF) & 0xFFFFFF));
            }
        }
        NameStyle result = new NameStyle(style.getInt("font_id", 0), style.getInt("effect_id", 0), colors);
        // 글꼴도 색도 기본값이면 스타일이 없는 것과 같다.
        return result.family() == null && colors.isEmpty() ? null : result;
    }

    /** 움직이는 장식의 장면들. 움직이지 않는 그림이거나 받지 못하면 null */
    private static @Nullable Animation animation(String url, User user) {
        Animation cached = ANIMATIONS.get(url);
        if (cached != null || recentlyFailed(url)) {
            return cached;
        }
        try (InputStream in = new ImageProxy(url).download().get(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            byte[] data = in.readNBytes(MAX_ANIMATION_BYTES + 1);
            if (data.length > MAX_ANIMATION_BYTES) {
                throw new java.io.IOException("그림이 너무 큼");
            }
            List<Apng.Frame> decoded = Apng.decode(data);
            if (decoded.size() < 2) {
                failed(url);
                return null;
            }
            // 카드에서 그리는 크기로 미리 줄여 둔다 (원본 그대로면 장식 하나에 20MB쯤 든다).
            List<BufferedImage> frames = new ArrayList<>();
            int[] delays = new int[decoded.size()];
            for (int i = 0; i < delays.length; i++) {
                frames.add(CardDraw.cover(decoded.get(i).image(), ProfileDecor.DECORATION_PIXELS, ProfileDecor.DECORATION_PIXELS));
                delays[i] = decoded.get(i).delayMs();
            }
            Animation animation = new Animation(frames, delays);
            if (ANIMATIONS.size() >= ANIMATION_CACHE_SIZE) {
                ANIMATIONS.clear();
            }
            ANIMATIONS.put(url, animation);
            return animation;
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            failed(url);
            LOGGER.warn("XP 카드용 움직이는 장식을 불러오지 못함: user={} {} {}", user.getId(), url, e.toString());
            return null;
        }
    }

    /** 움직이는 이름표의 장면들 (정지 그림과 같은 크기). 받거나 풀지 못하면 null */
    private static @Nullable Animation video(String url, BufferedImage still, User user) {
        Animation cached = ANIMATIONS.get(url);
        if (cached != null || recentlyFailed(url)) {
            return cached;
        }
        try (InputStream in = new ImageProxy(url).download().get(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            byte[] data = in.readNBytes(MAX_ANIMATION_BYTES + 1);
            if (data.length > MAX_ANIMATION_BYTES) {
                throw new java.io.IOException("동영상이 너무 큼");
            }
            Animation animation = VideoFrames.decode(data, still.getWidth(), still.getHeight());
            if (ANIMATIONS.size() >= ANIMATION_CACHE_SIZE) {
                ANIMATIONS.clear();
            }
            ANIMATIONS.put(url, animation);
            return animation;
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            failed(url);
            LOGGER.warn("XP 카드용 움직이는 이름표를 불러오지 못함: user={} {} {}", user.getId(), url, e.toString());
            return null;
        }
    }

    private static boolean recentlyFailed(String url) {
        Long at = FAILED_ANIMATIONS.get(url);
        return at != null && System.currentTimeMillis() - at <= FAILED_RETRY_MS;
    }

    private static void failed(String url) {
        if (FAILED_ANIMATIONS.size() >= USER_CACHE_SIZE) {
            FAILED_ANIMATIONS.clear();
        }
        FAILED_ANIMATIONS.put(url, System.currentTimeMillis());
    }

    private static @Nullable BufferedImage image(String url, User user) {
        BufferedImage cached = IMAGES.get(url);
        if (cached != null) {
            return cached;
        }
        try (InputStream in = new ImageProxy(url).download().get(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            BufferedImage image = ImageIO.read(in);
            if (image == null) {
                throw new java.io.IOException("그림을 읽을 수 없음");
            }
            if (IMAGES.size() >= IMAGE_CACHE_SIZE) {
                IMAGES.clear();
            }
            IMAGES.put(url, image);
            return image;
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            LOGGER.warn("XP 카드용 프로필 꾸미기 그림을 불러오지 못함: user={} {} {}", user.getId(), url, e.toString());
            return null;
        }
    }
}
