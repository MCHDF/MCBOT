package me.mchdf.mcbot.commands;

import me.mchdf.mcbot.database.query.DsUser;
import me.mchdf.mcbot.users.UserData;
import me.mchdf.mcbot.xp.XPCardLoader;
import me.mchdf.mcbot.xp.XPCardLoader.Snapshot;
import me.mchdf.mcbot.xp.XPManager;
import me.mchdf.mcbot.xp.card.CardData;
import me.mchdf.mcbot.xp.card.CardTheme;
import me.mchdf.mcbot.xp.card.XPCardRenderer;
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
import net.dv8tion.jda.api.interactions.callbacks.IReplyCallback;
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
 * {@code /xp}: XP 카드. 랭킹은 {@link XPLeaderboard}가 맡습니다.
 * <p>
 * "카드"는 카드만 보여 주고, "카드 수정"은 나만 보이는 메시지로 카드와 함께 선택 메뉴 · 버튼을 띄워 테마와 강조 색을 바꿉니다.
 * 고르면 미리보기만 바뀌고, "이 테마로 저장"을 눌러야 저장됩니다.
 * 지금 보여 주는 테마와 색은 버튼 ID에 담으므로 봇이 재시작해도 예전 카드의 버튼이 그대로 동작합니다.
 * <ul>
 *   <li>{@code xpcard:theme:<유저ID>}: 테마 선택 메뉴</li>
 *   <li>{@code xpcard:color:<유저ID>:<테마>:<색 번호>:<배너>}: 다음 강조 색으로</li>
 *   <li>{@code xpcard:bg:<유저ID>:<테마>:<색 번호>:<배너>}: 배경을 배너 ↔ 단색으로 (배너를 쓰는 테마에서만 보임)</li>
 *   <li>{@code xpcard:save:<유저ID>:<테마>:<색 번호>:<배너>}: 저장</li>
 * </ul>
 * {@code <배너>}는 1(프로필 배너를 배경으로) 또는 0(단색)이고, 없으면 1로 봅니다 (이 값이 생기기 전에 보낸 카드의 버튼).
 */
public class XP extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(XP.class);
    private static final String CARD_FAILED = "XP 카드를 만들지 못했습니다. 잠시 후 다시 시도해주세요.";
    private static final String EDIT_HINT = "-# 테마와 색은 `/xp`의 **카드 수정**에서 바꿀 수 있어요.";
    private static final String NOT_OWNER = "다른 사람의 카드는 바꿀 수 없어요. `/xp`의 **카드 수정**으로 내 카드를 열어 주세요.";

    private static final String PREFIX = "xpcard:";
    private static final String THEME_MENU = PREFIX + "theme:";
    private static final String COLOR_BUTTON = PREFIX + "color:";
    private static final String SAVE_BUTTON = PREFIX + "save:";
    private static final String BACKGROUND_BUTTON = PREFIX + "bg:";

    /** 카드 생성(아바타 다운로드 · DB 조회 · 렌더링)이 다른 이벤트 처리를 막지 않도록 따로 돌린다. */
    // 움직이는 카드는 XPCardRenderer가 동시에 4장까지만 만들므로, 그보다 많이 두어 정지 카드가 그 뒤에 밀리지 않게 한다.
    private static final ExecutorService CARD_EXECUTOR = daemonPool(6, "xp-card");
    /** DB에 테마를 저장하는 용도. 카드 그리기가 밀려도 저장은 바로 되도록 따로 둔다. */
    private static final ExecutorService SAVE_EXECUTOR = daemonPool(1, "xp-save");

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
            case "xp_ranking" -> XPLeaderboard.show(event);
            case "xp_card" -> showCard(event, false, false);
            case "xp_card_edit" -> showCard(event, true, true);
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
                XPManager.rankOf(level, data.getXP()), data.getCardTheme(), data.getCardAccent(), data.isCardBanner());
    }

    /**
     * 명령이나 버튼을 쓴 사람의 카드를 보여 준다.
     *
     * @param editable  true면 테마를 바꾸는 메뉴 · 버튼을 함께 보여 준다
     * @param ephemeral 나만 보이는 메시지로 보낼지. 수정 화면은 미리보기가 채널에 쌓이지 않도록 항상 그렇게 보낸다
     */
    static void showCard(IReplyCallback event, boolean editable, boolean ephemeral) {
        User user = event.getUser();
        // DM에서는 멤버가 없다. 그때는 전역 이름과 전역 프로필 사진을 쓴다.
        Member member = event.getMember();
        Snapshot saved = snapshot(user);

        // 아바타 다운로드와 이미지 생성이 3초를 넘길 수 있어 먼저 응답을 예약한다.
        event.deferReply(ephemeral).queue();
        CompletableFuture
                .supplyAsync(() -> renderCard(saved, saved, user, member, null, editable), CARD_EXECUTOR)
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
        // 테마마다 색 구성이 다르므로, 테마를 바꾸면 그 테마의 기본 색부터 보여 준다. 배경 선택은 저장된 값을 따른다.
        preview(event, theme, 0, null);
    }

    @Override
    public void onButtonInteraction(@NotNull ButtonInteractionEvent event) {
        String id = event.getComponentId();
        String prefix;
        if (id.startsWith(SAVE_BUTTON)) {
            prefix = SAVE_BUTTON;
        } else if (id.startsWith(COLOR_BUTTON)) {
            prefix = COLOR_BUTTON;
        } else if (id.startsWith(BACKGROUND_BUTTON)) {
            prefix = BACKGROUND_BUTTON;
        } else {
            return;
        }
        // <유저ID>:<테마>:<색 번호>[:<배너>]
        String[] parts = id.substring(prefix.length()).split(":");
        if (parts.length != 3 && parts.length != 4) {
            event.reply(CARD_FAILED).setEphemeral(true).queue();
            return;
        }
        if (!isOwner(event, parts[0])) {
            return;
        }
        CardTheme theme = CardTheme.fromKey(parts[1]);
        int accent = theme.validAccent(parseInt(parts[2]));
        boolean banner = parts.length < 4 || !parts[3].equals("0");

        if (prefix.equals(SAVE_BUTTON)) {
            save(event, theme, accent, banner);
        } else if (prefix.equals(COLOR_BUTTON)) {
            preview(event, theme, (accent + 1) % theme.accentCount(), banner);
        } else {
            preview(event, theme, accent, !banner);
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

    /**
     * 고른 테마 · 색 · 배경으로 카드를 다시 그려 보여 준다. 저장하지는 않는다.
     *
     * @param banner 배너를 배경으로 쓸지. null이면 저장된 값
     */
    private static void preview(GenericComponentInteractionCreateEvent event, CardTheme theme, int accent, @Nullable Boolean banner) {
        Snapshot saved = snapshot(event.getUser());
        update(event, saved, saved.withCard(theme, accent, banner != null ? banner : saved.banner()), null);
    }

    private static void save(ButtonInteractionEvent event, CardTheme theme, int accent, boolean banner) {
        User user = event.getUser();
        UserData data = XPManager.userData(user);
        data.setCard(theme, accent);
        // 배경 선택은 배너를 쓰는 테마에서만 바꿀 수 있으므로, 다른 테마를 저장할 때는 저장된 값을 건드리지 않는다.
        if (theme.usesBanner) {
            data.setCardBanner(banner);
        }
        boolean savedBanner = data.isCardBanner();
        Snapshot saved = snapshot(user);

        Member member = event.getMember();
        event.deferEdit().queue();
        // 저장과 카드 그리기를 나눈다: 카드를 다시 그리지 못해도 저장 결과는 그대로 알려 준다.
        CompletableFuture
                .supplyAsync(() -> DsUser.saveCardTheme(user.getId(), theme, accent, savedBanner), SAVE_EXECUTOR)
                .thenAccept(stored -> {
                    String notice = stored
                            ? "-# ✅ **" + theme.label + "** 테마를 저장했어요."
                            : "-# ⚠️ 지금은 이 테마로 보이지만 저장하지 못했어요. 봇이 재시작하면 원래대로 돌아가요.";
                    CompletableFuture
                            .supplyAsync(() -> renderCard(saved, saved, user, member, notice, true), CARD_EXECUTOR)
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
                .supplyAsync(() -> renderCard(saved, shown, user, member, notice, true), CARD_EXECUTOR)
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
     * @param editable 테마를 바꾸는 메뉴 · 버튼을 붙일지
     * @return 실패하면 null
     */
    private static @Nullable RenderedCard renderCard(Snapshot saved, Snapshot shown, User user, @Nullable Member member,
                                                     @Nullable String notice, boolean editable) {
        try {
            CardData data = XPCardLoader.load(shown, user, member, true);
            // 프로필 장식이 움직이면 움직이는 WebP로, 아니면(또는 만들지 못하면) PNG로 올린다.
            byte[] image = XPCardRenderer.animatedWebp(shown.theme(), data);
            String extension = ".webp";
            if (image == null) {
                image = XPCardRenderer.png(XPCardRenderer.card(shown.theme(), data));
                extension = ".png";
            }
            // 이름이 같으면 Discord가 예전 이미지를 보여 줄 수 있어 매번 다른 이름으로 올린다.
            FileUpload file = FileUpload.fromData(image, "xp_card_" + shown.userId() + "_" + System.currentTimeMillis() + extension);
            boolean isSaved = saved.theme() == shown.theme() && saved.accent() == shown.accent()
                    && (!shown.theme().usesBanner || saved.banner() == shown.banner());
            return new RenderedCard(cardMessage(shown, data, file, isSaved, notice, editable));
        } catch (Exception e) {
            LOGGER.error("XP 카드 생성 실패: user={}", shown.userId(), e);
            return null;
        }
    }

    private static Container cardMessage(Snapshot shown, CardData data, FileUpload file, boolean isSaved,
                                         @Nullable String notice, boolean editable) {
        CardTheme theme = shown.theme();
        if (!editable) {
            return Container.of(
                    TextDisplay.of("### " + MarkdownSanitizer.escape(data.displayName()) + " · LV." + data.level()),
                    MediaGallery.of(MediaGalleryItem.fromFile(file)
                            .withDescription(data.displayName() + "의 XP 카드: 레벨 " + data.level() + ", 순위 " + data.rankText())),
                    TextDisplay.of(EDIT_HINT)
            ).withAccentColor(data.accent());
        }
        String state = shown.userId() + ":" + theme.key + ":" + shown.accent() + ":" + (shown.banner() ? 1 : 0);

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
        List<Button> buttons = new ArrayList<>();
        buttons.add(Button.success(SAVE_BUTTON + state, isSaved ? "저장됨" : "이 테마로 저장").withDisabled(isSaved));
        buttons.add(Button.secondary(COLOR_BUTTON + state,
                "강조 색상 바꾸기 (" + (shown.accent() + 1) + "/" + theme.accentCount() + ")"));
        if (theme.usesBanner) {
            // 버튼에는 지금 상태를 적는다. 누르면 반대로 바뀐다.
            String label = !shown.banner() ? "배경: 단색"
                    : data.banner() != null ? "배경: 프로필 배너"
                    : "배경: 프로필 배너 (배너 없음)";
            buttons.add(Button.secondary(BACKGROUND_BUTTON + state, label));
        }
        children.add(ActionRow.of(buttons));
        if (notice != null) {
            children.add(TextDisplay.of(notice));
        } else if (!isSaved) {
            children.add(TextDisplay.of("-# 미리보기예요. **이 테마로 저장**을 눌러야 내 카드에 반영돼요."));
        }
        return Container.of(children).withAccentColor(data.accent());
    }
}
