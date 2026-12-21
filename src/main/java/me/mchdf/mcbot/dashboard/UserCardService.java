package me.mchdf.mcbot.dashboard;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import me.mchdf.mcbot.database.query.DsUser;
import me.mchdf.mcbot.users.UserData;
import me.mchdf.mcbot.users.UserDataManager;
import me.mchdf.mcbot.xp.XPCardLoader;
import me.mchdf.mcbot.xp.XPCardLoader.Snapshot;
import me.mchdf.mcbot.xp.XPManager;
import me.mchdf.mcbot.xp.card.CardData;
import me.mchdf.mcbot.xp.card.CardTheme;
import me.mchdf.mcbot.xp.card.XPCardRenderer;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.exceptions.ErrorResponseException;
import net.dv8tion.jda.api.requests.ErrorResponse;

/**
 * 관리 홈페이지에서 자기 XP 카드를 고치는 기능. {@code /xp}의 "카드 수정"과 같은 값(테마 · 강조 색 · 배경)을 같은 곳에 저장합니다.
 * <p>
 * 서버 설정과 달리 서버 소유자가 아니어도 쓸 수 있고, 항상 요청한 사용자 자신의 카드만 다룹니다.
 */
final class UserCardService {

    private static final Logger LOGGER = LoggerFactory.getLogger(UserCardService.class);
    private static final int DISCORD_TIMEOUT_SECONDS = 5;

    /** 미리보기를 여러 번 그리는 동안 프로필 사진 · 배너를 다시 받지 않는 시간 */
    private static final long IMAGE_CACHE_MS = 2 * 60 * 1000L;
    private static final int IMAGE_CACHE_SIZE = 200;

    /**
     * 받아 둔 프로필 사진 · 배너. 배너는 배너를 쓰는 테마를 처음 그릴 때 받습니다.
     * 받지 못한 그림은 넣어 두지 않으므로(avatar가 null, bannerLoaded가 false) 다음 미리보기에서 다시 받습니다.
     *
     * @param bannerLoaded 배너가 있는지 확인했는지 (확인했는데 없으면 banner가 null)
     */
    private record Images(long at, @Nullable BufferedImage avatar, boolean bannerLoaded, @Nullable BufferedImage banner) {
    }

    /** 고른 카드 모양 */
    record Choice(CardTheme theme, int accent, boolean banner) {
    }

    private final JDA jda;
    private final Map<Long, Images> images = new ConcurrentHashMap<>();

    UserCardService(JDA jda) {
        this.jda = jda;
    }

    // ------------------------------------------------------------------ 조회 · 저장

    JsonObject card(long userId) throws ApiException {
        return json(user(userId), snapshot(userId));
    }

    JsonObject update(long userId, JsonObject body) throws ApiException {
        Snapshot saved = snapshot(userId);
        Choice choice = choice(body.get("theme"), body.get("accent"), body.get("banner"), saved);

        User user = user(userId);
        // 처음 쓰는 유저면 여기서 등록된다 (/xp와 같은 방식).
        UserData data = XPManager.userData(user);
        // 배경 선택은 배너를 쓰는 테마에서만 바꿀 수 있으므로, 다른 테마를 저장할 때는 저장된 값을 건드리지 않는다.
        boolean banner = choice.theme().usesBanner ? choice.banner() : data.isCardBanner();
        if (!DsUser.saveCardTheme(user.getId(), choice.theme(), choice.accent(), banner)) {
            throw ApiException.saveFailed();
        }
        data.setCard(choice.theme(), choice.accent());
        data.setCardBanner(banner);
        LOGGER.info("XP 카드 저장 (user {}, {} · 색 {} · 배너 {}, 대시보드)", user.getId(), choice.theme().key, choice.accent(), banner);
        return json(user, snapshot(userId));
    }

    /** 고른 모양으로 그린 카드(PNG). 저장하지는 않습니다. 빠진 값은 저장된 값을 씁니다. */
    byte[] preview(long userId, @Nullable String theme, @Nullable String accent, @Nullable String banner) throws ApiException {
        Snapshot saved = snapshot(userId);
        Choice choice = choice(theme, accent, banner, saved);
        Snapshot shown = saved.withCard(choice.theme(), choice.accent(), choice.banner());

        User user = user(userId);
        boolean wantsBanner = shown.theme().usesBanner && shown.banner();
        Images loaded = images(user, wantsBanner);
        CardData data = XPCardLoader.load(shown, user, loaded.avatar(), loaded.banner());
        try {
            return XPCardRenderer.png(XPCardRenderer.card(shown.theme(), data));
        } catch (IOException e) {
            LOGGER.error("XP 카드 미리보기 생성 실패 (user {})", user.getId(), e);
            throw new ApiException(500, "internal", "카드를 그리지 못했어요. 잠시 후 다시 시도해 주세요.");
        }
    }

    // ------------------------------------------------------------------ 입력 확인

    /** 저장 요청(JSON)에서 고른 모양을 읽습니다. theme과 accent는 꼭 있어야 하고, banner가 없으면 저장된 값을 씁니다. */
    static Choice choice(@Nullable JsonElement theme, @Nullable JsonElement accent, @Nullable JsonElement banner,
                         Snapshot saved) throws ApiException {
        if (theme == null || !theme.isJsonPrimitive() || !theme.getAsJsonPrimitive().isString()) {
            throw ApiException.badRequest("theme은 문자열이어야 해요.");
        }
        if (accent == null || !accent.isJsonPrimitive() || !accent.getAsJsonPrimitive().isNumber()) {
            throw ApiException.badRequest("accent는 숫자여야 해요.");
        }
        if (banner != null && !banner.isJsonNull()
                && !(banner.isJsonPrimitive() && banner.getAsJsonPrimitive().isBoolean())) {
            throw ApiException.badRequest("banner는 true 또는 false여야 해요.");
        }
        double number = accent.getAsDouble();
        if (number != Math.rint(number)) {
            throw ApiException.badRequest("accent는 정수여야 해요.");
        }
        return choice(theme.getAsString(), Long.toString((long) number),
                banner == null || banner.isJsonNull() ? null : Boolean.toString(banner.getAsBoolean()), saved);
    }

    /** 미리보기 주소의 값에서 고른 모양을 읽습니다. 빠진 값은 저장된 값을 씁니다. */
    static Choice choice(@Nullable String themeKey, @Nullable String accentText, @Nullable String bannerText,
                         Snapshot saved) throws ApiException {
        CardTheme theme = saved.theme();
        if (themeKey != null) {
            theme = theme(themeKey);
            if (theme == null) {
                throw ApiException.invalid(List.of("없는 카드 테마예요. 화면을 새로 고친 뒤 다시 골라 주세요."));
            }
        }
        // 테마마다 색 구성이 다르므로, 테마만 바꿨으면 그 테마의 기본 색
        int accent = theme == saved.theme() ? saved.accent() : 0;
        if (accentText != null) {
            try {
                accent = Integer.parseInt(accentText);
            } catch (NumberFormatException e) {
                throw ApiException.badRequest("accent는 숫자여야 해요.");
            }
            if (accent < 0 || accent >= theme.accentCount()) {
                throw ApiException.invalid(List.of("이 테마에 없는 강조 색이에요. 다시 골라 주세요."));
            }
        }
        boolean banner = saved.banner();
        if (bannerText != null) {
            switch (bannerText) {
                case "true", "1" -> banner = true;
                case "false", "0" -> banner = false;
                default -> throw ApiException.badRequest("banner는 true 또는 false여야 해요.");
            }
        }
        return new Choice(theme, accent, banner);
    }

    /** 이름으로 테마를 찾습니다. {@link CardTheme#fromKey}와 달리 모르는 이름이면 null */
    private static @Nullable CardTheme theme(String key) {
        for (CardTheme theme : CardTheme.values()) {
            if (theme.key.equals(key)) {
                return theme;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ helpers

    /** 지금 저장된 값. 봇을 써 본 적이 없는 유저는 기본값 (조회만으로는 유저를 등록하지 않음) */
    private static Snapshot snapshot(long userId) {
        String id = Long.toUnsignedString(userId);
        UserData data = UserDataManager.getData().fromUser(id);
        if (data == null) {
            return new Snapshot(id, "", 1, 0, XPManager.rankOf(1, 0), CardTheme.DEFAULT, 0, true);
        }
        int level = Math.max(1, data.getLevel());
        return new Snapshot(id, data.getName(), level, data.getXP(), XPManager.rankOf(level, data.getXP()),
                data.getCardTheme(), data.getCardAccent(), data.isCardBanner());
    }

    private User user(long userId) throws ApiException {
        try {
            return jda.retrieveUserById(userId).submit().get(DISCORD_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw discordUnavailable();
        } catch (ExecutionException e) {
            if (e.getCause() instanceof ErrorResponseException response
                    && response.getErrorResponse() == ErrorResponse.UNKNOWN_USER) {
                throw new ApiException(404, "user_not_found", "Discord에서 계정을 찾을 수 없어요.");
            }
            LOGGER.warn("대시보드용 유저 조회 실패 (user {}): {}", Long.toUnsignedString(userId), e.getCause().toString());
            throw discordUnavailable();
        } catch (Exception e) {
            LOGGER.warn("대시보드용 유저 조회 실패 (user {}): {}", Long.toUnsignedString(userId), e.toString());
            throw discordUnavailable();
        }
    }

    private static ApiException discordUnavailable() {
        return new ApiException(503, "discord_unavailable", "Discord에서 계정 정보를 가져오지 못했어요. 잠시 후 다시 시도해 주세요.");
    }

    private Images images(User user, boolean wantsBanner) {
        long now = System.currentTimeMillis();
        Images cached = images.get(user.getIdLong());
        if (cached == null || now - cached.at() > IMAGE_CACHE_MS) {
            cached = new Images(now, null, false, null);
        }
        boolean needsAvatar = cached.avatar() == null;
        boolean needsBanner = wantsBanner && !cached.bannerLoaded();
        if (!needsAvatar && !needsBanner) {
            return cached;
        }
        BufferedImage avatar = needsAvatar ? XPCardLoader.avatar(user, null) : cached.avatar();
        boolean bannerLoaded = cached.bannerLoaded();
        BufferedImage banner = cached.banner();
        if (needsBanner) {
            try {
                banner = XPCardLoader.loadBanner(user);
                bannerLoaded = true;
            } catch (Exception e) {
                // 이번 카드는 배너 없이 그리고, 다음 미리보기에서 다시 받는다.
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                LOGGER.warn("XP 카드 미리보기용 배너를 불러오지 못함: user={} {}", user.getId(), e.toString());
            }
        }
        cached = new Images(cached.at(), avatar, bannerLoaded, banner);
        if (images.size() >= IMAGE_CACHE_SIZE) {
            images.values().removeIf(entry -> now - entry.at() > IMAGE_CACHE_MS);
            if (images.size() >= IMAGE_CACHE_SIZE) {
                images.clear();
            }
        }
        images.put(user.getIdLong(), cached);
        return cached;
    }

    private static JsonObject json(User user, Snapshot snapshot) {
        JsonObject profile = new JsonObject();
        profile.addProperty("name", user.getEffectiveName());
        profile.addProperty("level", snapshot.level());
        profile.addProperty("xp", snapshot.xp());
        profile.addProperty("requiredXp", XPManager.requiredXP(snapshot.level()));
        profile.addProperty("rank", snapshot.rank());

        JsonObject card = new JsonObject();
        card.addProperty("theme", snapshot.theme().key);
        card.addProperty("accent", snapshot.accent());
        card.addProperty("banner", snapshot.banner());

        JsonObject json = new JsonObject();
        json.add("profile", profile);
        json.add("card", card);
        json.add("themes", themes());
        return json;
    }

    /** 고를 수 있는 테마와 색. 화면이 봇의 정의를 그대로 따라가도록 함께 내려 줌 */
    static JsonArray themes() {
        JsonArray themes = new JsonArray();
        for (CardTheme theme : CardTheme.values()) {
            JsonObject item = new JsonObject();
            item.addProperty("key", theme.key);
            item.addProperty("label", theme.label);
            item.addProperty("description", theme.description);
            item.addProperty("usesBanner", theme.usesBanner);
            JsonArray accents = new JsonArray();
            for (int i = 0; i < theme.accentCount(); i++) {
                accents.add(String.format("#%06X", theme.accent(i).getRGB() & 0xFFFFFF));
            }
            item.add("accents", accents);
            themes.add(item);
        }
        return themes;
    }
}
