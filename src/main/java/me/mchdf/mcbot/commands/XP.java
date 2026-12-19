package me.mchdf.mcbot.commands;

import me.mchdf.mcbot.database.query.DsUser;
import me.mchdf.mcbot.users.UserData;
import me.mchdf.mcbot.xp.XPCardLoader;
import me.mchdf.mcbot.xp.XPCardLoader.Snapshot;
import me.mchdf.mcbot.xp.XPManager;
import me.mchdf.mcbot.xp.card.CardData;
import me.mchdf.mcbot.xp.card.CardTheme;
import me.mchdf.mcbot.xp.card.LeaderboardRenderer;
import me.mchdf.mcbot.xp.card.XPCardRenderer;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.components.container.Container;
import net.dv8tion.jda.api.components.container.ContainerChildComponent;
import net.dv8tion.jda.api.components.mediagallery.MediaGallery;
import net.dv8tion.jda.api.components.mediagallery.MediaGalleryItem;
import net.dv8tion.jda.api.components.selections.SelectOption;
import net.dv8tion.jda.api.components.selections.StringSelectMenu;
import net.dv8tion.jda.api.components.textdisplay.TextDisplay;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.GenericComponentInteractionCreateEvent;
import net.dv8tion.jda.api.events.interaction.component.StringSelectInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.utils.FileUpload;
import net.dv8tion.jda.api.utils.MarkdownSanitizer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * {@code /xp}: XP 카드와 리더보드.
 * <p>
 * 카드 아래의 선택 메뉴 · 버튼으로 카드 주인이 테마와 강조 색을 바꿉니다.
 * 고르면 미리보기만 바뀌고, "이 테마로 저장"을 눌러야 저장됩니다.
 * 지금 보여 주는 테마와 색은 버튼 ID에 담으므로 봇이 재시작해도 예전 카드의 버튼이 그대로 동작합니다.
 * <ul>
 *   <li>{@code xpcard:theme:<유저ID>}: 테마 선택 메뉴</li>
 *   <li>{@code xpcard:color:<유저ID>:<테마>:<색 번호>}: 다음 강조 색으로</li>
 *   <li>{@code xpcard:save:<유저ID>:<테마>:<색 번호>}: 저장</li>
 * </ul>
 */
public class XP extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(XP.class);
    private static final String CARD_FAILED = "XP 카드를 만들지 못했습니다. 잠시 후 다시 시도해주세요.";
    private static final String RANKING_FAILED = "랭킹을 불러오지 못했습니다. 잠시 후 다시 시도해주세요.";
    private static final String NOT_OWNER = "다른 사람의 카드는 바꿀 수 없어요. `/xp`로 내 카드를 열어 주세요.";

    private static final String PREFIX = "xpcard:";
    private static final String THEME_MENU = PREFIX + "theme:";
    private static final String COLOR_BUTTON = PREFIX + "color:";
    private static final String SAVE_BUTTON = PREFIX + "save:";

    private static final int RANKING_SIZE = 10;
    /** 리더보드에서 각자의 테마 카드로 보여 주는 인원 */
    private static final int RANKING_CARDS = 3;

    /** 카드 생성(아바타 다운로드 · DB 조회 · 렌더링)이 다른 이벤트 처리를 막지 않도록 따로 돌린다. */
    private static final ExecutorService CARD_EXECUTOR = daemonPool(2, "xp-card");
    /** 리더보드는 오래 걸릴 수 있어, 카드 요청이 그 뒤에서 기다리지 않도록 따로 돌린다. */
    private static final ExecutorService RANKING_EXECUTOR = daemonPool(1, "xp-ranking");
    /** DB에 테마를 저장하는 용도. 카드 그리기가 밀려도 저장은 바로 되도록 따로 둔다. */
    private static final ExecutorService SAVE_EXECUTOR = daemonPool(1, "xp-save");
    /** 리더보드에 나오는 유저들의 프로필을 한꺼번에 받아 오는 용도 */
    private static final ExecutorService FETCH_EXECUTOR = daemonPool(4, "xp-fetch");

    private static ExecutorService daemonPool(int size, String name) {
        AtomicInteger count = new AtomicInteger();
        return Executors.newFixedThreadPool(size, runnable -> {
            Thread thread = new Thread(runnable, name + "-" + count.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
    }

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("xp")) {
            return;
        }

        switch (event.getOption("option").getAsString()) {
            case "xp_ranking" -> showRanking(event);
            case "xp_card" -> showCard(event);
            default -> event.reply("알 수 없는 옵션입니다.").setEphemeral(true).queue();
        }
    }

    // ------------------------------------------------------------------ 카드

    /** 카드 한 장을 메시지로 만든 결과 */
    private record RenderedCard(Container message) {
    }

    /** 유저 데이터는 이벤트 스레드에서만 다루므로, 카드에 필요한 값을 여기서 읽어 복사한다. */
    private static Snapshot snapshot(User user) {
        UserData data = XPManager.userData(user);
        int level = Math.max(1, data.getLevel());
        return new Snapshot(user.getId(), data.getName(), level, data.getXP(),
                XPManager.rankOf(level, data.getXP()), data.getCardTheme(), data.getCardAccent());
    }

    private static void showCard(SlashCommandInteractionEvent event) {
        User user = event.getUser();
        // DM에서는 멤버가 없다. 그때는 전역 이름과 전역 프로필 사진을 쓴다.
        Member member = event.getMember();
        Snapshot saved = snapshot(user);

        // 아바타 다운로드와 이미지 생성이 3초를 넘길 수 있어 먼저 응답을 예약한다.
        event.deferReply().queue();
        CompletableFuture
                .supplyAsync(() -> renderCard(saved, saved, user, member, null), CARD_EXECUTOR)
                .orTimeout(20, TimeUnit.SECONDS)
                .whenComplete((card, error) -> {
                    if (error != null || card == null) {
                        LOGGER.error("XP 카드 생성 실패: user={}", user.getId(), error);
                        event.getHook().sendMessage(CARD_FAILED).queue();
                        return;
                    }
                    event.getHook().sendMessageComponents(card.message()).useComponentsV2()
                            .setAllowedMentions(List.of()).queue();
                });
    }

    @Override
    public void onStringSelectInteraction(@NotNull StringSelectInteractionEvent event) {
        String id = event.getComponentId();
        if (!id.startsWith(THEME_MENU)) {
            return;
        }
        if (!isOwner(event, id.substring(THEME_MENU.length()))) {
            return;
        }
        CardTheme theme = CardTheme.fromKey(event.getValues().isEmpty() ? null : event.getValues().get(0));
        // 테마마다 색 구성이 다르므로, 테마를 바꾸면 그 테마의 기본 색부터 보여 준다.
        preview(event, theme, 0);
    }

    @Override
    public void onButtonInteraction(@NotNull ButtonInteractionEvent event) {
        String id = event.getComponentId();
        boolean save = id.startsWith(SAVE_BUTTON);
        if (!save && !id.startsWith(COLOR_BUTTON)) {
            return;
        }
        // <유저ID>:<테마>:<색 번호>
        String[] parts = id.substring((save ? SAVE_BUTTON : COLOR_BUTTON).length()).split(":");
        if (parts.length != 3) {
            event.reply(CARD_FAILED).setEphemeral(true).queue();
            return;
        }
        if (!isOwner(event, parts[0])) {
            return;
        }
        CardTheme theme = CardTheme.fromKey(parts[1]);
        int accent = theme.validAccent(parseInt(parts[2]));

        if (save) {
            save(event, theme, accent);
        } else {
            preview(event, theme, (accent + 1) % theme.accentCount());
        }
    }

    /** 카드 주인이 아니면 안내하고 false를 돌려준다. */
    private static boolean isOwner(GenericComponentInteractionCreateEvent event, String ownerId) {
        if (event.getUser().getId().equals(ownerId)) {
            return true;
        }
        event.reply(NOT_OWNER).setEphemeral(true).queue();
        return false;
    }

    private static int parseInt(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** 고른 테마 · 색으로 카드를 다시 그려 보여 준다. 저장하지는 않는다. */
    private static void preview(GenericComponentInteractionCreateEvent event, CardTheme theme, int accent) {
        Snapshot saved = snapshot(event.getUser());
        update(event, saved, saved.withCard(theme, accent), null);
    }

    private static void save(ButtonInteractionEvent event, CardTheme theme, int accent) {
        User user = event.getUser();
        XPManager.userData(user).setCard(theme, accent);
        Snapshot saved = snapshot(user);

        Member member = event.getMember();
        event.deferEdit().queue();
        // 저장과 카드 그리기를 나눈다: 카드를 다시 그리지 못해도 저장 결과는 그대로 알려 준다.
        CompletableFuture
                .supplyAsync(() -> DsUser.saveCardTheme(user.getId(), theme, accent), SAVE_EXECUTOR)
                .thenAccept(stored -> {
                    String notice = stored
                            ? "-# ✅ **" + theme.label + "** 테마를 저장했어요. 리더보드에서도 이 카드로 보여요."
                            : "-# ⚠️ 지금은 이 테마로 보이지만 저장하지 못했어요. 봇이 재시작하면 원래대로 돌아가요.";
                    CompletableFuture
                            .supplyAsync(() -> renderCard(saved, saved, user, member, notice), CARD_EXECUTOR)
                            .orTimeout(20, TimeUnit.SECONDS)
                            .whenComplete((card, error) -> {
                                if (error == null && card != null) {
                                    finishUpdate(event, user, card, null);
                                    return;
                                }
                                LOGGER.error("저장 후 XP 카드 다시 그리기 실패: user={}", user.getId(), error);
                                event.getHook().sendMessage(notice.substring("-# ".length())
                                        + "\n카드를 다시 그리지는 못했어요. `/xp`로 다시 열어 주세요.").setEphemeral(true).queue();
                            });
                })
                .exceptionally(error -> {
                    LOGGER.error("XP 카드 테마 저장 실패: user={}", user.getId(), error);
                    event.getHook().sendMessage(CARD_FAILED).setEphemeral(true).queue();
                    return null;
                });
    }

    private static void update(GenericComponentInteractionCreateEvent event, Snapshot saved, Snapshot shown, @Nullable String notice) {
        User user = event.getUser();
        Member member = event.getMember();
        event.deferEdit().queue();
        CompletableFuture
                .supplyAsync(() -> renderCard(saved, shown, user, member, notice), CARD_EXECUTOR)
                .orTimeout(20, TimeUnit.SECONDS)
                .whenComplete((card, error) -> finishUpdate(event, user, card, error));
    }

    private static void finishUpdate(GenericComponentInteractionCreateEvent event, User user, @Nullable RenderedCard card, @Nullable Throwable error) {
        if (error != null || card == null) {
            LOGGER.error("XP 카드 생성 실패: user={}", user.getId(), error);
            event.getHook().sendMessage(CARD_FAILED).setEphemeral(true).queue();
            return;
        }
        event.getHook().editOriginalComponents(card.message()).useComponentsV2()
                .setAllowedMentions(List.of()).queue();
    }

    /**
     * 카드를 그려 메시지로 만든다. 이벤트 스레드 밖에서 부른다.
     *
     * @param saved 저장된 상태 (저장 버튼을 누를 수 있는지 판단)
     * @param shown 지금 보여 줄 상태 (미리보기면 saved와 테마 · 색이 다름)
     * @return 실패하면 null
     */
    private static @Nullable RenderedCard renderCard(Snapshot saved, Snapshot shown, User user, @Nullable Member member, @Nullable String notice) {
        try {
            CardData data = XPCardLoader.load(shown, user, member);
            byte[] png = XPCardRenderer.png(XPCardRenderer.card(shown.theme(), data));
            // 이름이 같으면 Discord가 예전 이미지를 보여 줄 수 있어 매번 다른 이름으로 올린다.
            FileUpload file = FileUpload.fromData(png, "xp_card_" + shown.userId() + "_" + System.currentTimeMillis() + ".png");
            boolean isSaved = saved.theme() == shown.theme() && saved.accent() == shown.accent();
            return new RenderedCard(cardMessage(shown, data, file, isSaved, notice));
        } catch (Exception e) {
            LOGGER.error("XP 카드 생성 실패: user={}", shown.userId(), e);
            return null;
        }
    }

    private static Container cardMessage(Snapshot shown, CardData data, FileUpload file, boolean isSaved, @Nullable String notice) {
        CardTheme theme = shown.theme();
        String state = shown.userId() + ":" + theme.key + ":" + shown.accent();

        StringSelectMenu.Builder menu = StringSelectMenu.create(THEME_MENU + shown.userId())
                .setPlaceholder("카드 테마");
        for (CardTheme option : CardTheme.values()) {
            menu.addOptions(SelectOption.of("카드 테마: " + option.label, option.key)
                    .withDescription(option.description)
                    .withDefault(option == theme));
        }

        List<ContainerChildComponent> children = new ArrayList<>();
        children.add(TextDisplay.of("### " + MarkdownSanitizer.escape(data.displayName()) + " · LV." + data.level()));
        children.add(MediaGallery.of(MediaGalleryItem.fromFile(file)
                .withDescription(data.displayName() + "의 XP 카드: 레벨 " + data.level() + ", 순위 " + data.rankText())));
        children.add(ActionRow.of(menu.build()));
        children.add(ActionRow.of(
                Button.success(SAVE_BUTTON + state, isSaved ? "저장됨" : "이 테마로 저장").withDisabled(isSaved),
                Button.secondary(COLOR_BUTTON + state,
                        "강조 색상 바꾸기 (" + (shown.accent() + 1) + "/" + theme.accentCount() + ")")
        ));
        if (notice != null) {
            children.add(TextDisplay.of(notice));
        } else if (!isSaved) {
            children.add(TextDisplay.of("-# 미리보기예요. **이 테마로 저장**을 눌러야 내 카드에 반영돼요."));
        }
        return Container.of(children).withAccentColor(data.accent());
    }

    // ------------------------------------------------------------------ 리더보드

    public static void showRanking(SlashCommandInteractionEvent event) {
        // 유저 데이터는 이벤트 스레드에서 읽는다.
        // 레벨과 XP가 같으면 카드(XPManager.rankOf)와 똑같이 같은 순위를 준다.
        List<UserData> top = XPManager.topUsers(RANKING_SIZE);
        List<Snapshot> snapshots = new ArrayList<>();
        for (int i = 0; i < top.size(); i++) {
            UserData data = top.get(i);
            // 4위부터는 한 줄로만 나오므로 테마에 딸린 것(배너 · 최근 7일 XP)을 받아 올 필요가 없다.
            CardTheme theme = i < RANKING_CARDS ? data.getCardTheme() : CardTheme.DEFAULT;
            int accent = i < RANKING_CARDS ? data.getCardAccent() : 0;
            int rank = i + 1;
            if (i > 0 && top.get(i - 1).getLevel() == data.getLevel() && top.get(i - 1).getXP() == data.getXP()) {
                rank = snapshots.get(i - 1).rank();
            }
            snapshots.add(new Snapshot(data.getId(), data.getName(), Math.max(1, data.getLevel()), data.getXP(), rank, theme, accent));
        }

        JDA jda = event.getJDA();
        event.deferReply().queue();
        CompletableFuture
                .supplyAsync(() -> renderRanking(jda, snapshots), RANKING_EXECUTOR)
                .orTimeout(40, TimeUnit.SECONDS)
                .whenComplete((file, error) -> {
                    if (error != null || file == null) {
                        LOGGER.error("XP 리더보드 생성 실패", error);
                        event.getHook().sendMessage(RANKING_FAILED).queue();
                        return;
                    }
                    event.getHook().sendMessageComponents(Container.of(MediaGallery.of(
                                    MediaGalleryItem.fromFile(file).withDescription("MCBOT XP 리더보드 상위 " + snapshots.size() + "명"))))
                            .useComponentsV2().setAllowedMentions(List.of()).queue();
                });
    }

    /** 리더보드 이미지를 만든다. 이벤트 스레드 밖에서 부른다. 실패하면 null */
    private static @Nullable FileUpload renderRanking(JDA jda, List<Snapshot> snapshots) {
        try {
            // 유저 조회와 프로필 사진 다운로드를 한 명씩 하면 오래 걸리므로 동시에 받는다.
            List<CompletableFuture<LeaderboardRenderer.Entry>> loading = snapshots.stream()
                    .map(snapshot -> CompletableFuture.supplyAsync(() -> {
                        CardData data = XPCardLoader.load(snapshot, retrieveUser(jda, snapshot.userId()), null);
                        return new LeaderboardRenderer.Entry(snapshot.theme(), data, XPManager.totalXP(snapshot.level(), snapshot.xp()));
                    }, FETCH_EXECUTOR))
                    .toList();
            List<LeaderboardRenderer.Entry> entries = new ArrayList<>();
            for (CompletableFuture<LeaderboardRenderer.Entry> entry : loading) {
                entries.add(entry.get(30, TimeUnit.SECONDS));
            }
            byte[] png = XPCardRenderer.png(LeaderboardRenderer.render("MCBOT XP 리더보드", entries));
            return FileUpload.fromData(png, "xp_leaderboard_" + System.currentTimeMillis() + ".png");
        } catch (Exception e) {
            LOGGER.error("XP 리더보드 생성 실패", e);
            return null;
        }
    }

    /** Discord에서 유저를 찾는다. 탈퇴했거나 조회에 실패하면 null (저장된 이름만으로 그린다) */
    private static @Nullable User retrieveUser(JDA jda, String userId) {
        try {
            return jda.retrieveUserById(userId).submit().get(5, TimeUnit.SECONDS);
        } catch (Exception e) {
            LOGGER.warn("리더보드용 유저 조회 실패: user={} {}", userId, e.toString());
            return null;
        }
    }
}
