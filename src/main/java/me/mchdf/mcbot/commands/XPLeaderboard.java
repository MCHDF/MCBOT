package me.mchdf.mcbot.commands;

import me.mchdf.mcbot.users.UserData;
import me.mchdf.mcbot.users.UserDataManager;
import me.mchdf.mcbot.xp.XPCardLoader;
import me.mchdf.mcbot.xp.XPCardLoader.Snapshot;
import me.mchdf.mcbot.xp.XPHistory;
import me.mchdf.mcbot.xp.XPManager;
import me.mchdf.mcbot.xp.XPRanking;
import me.mchdf.mcbot.xp.XPRanking.Period;
import me.mchdf.mcbot.xp.XPRanking.Player;
import me.mchdf.mcbot.xp.XPRanking.Ranked;
import me.mchdf.mcbot.xp.card.CardData;
import me.mchdf.mcbot.xp.card.XPCardRenderer;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.components.container.Container;
import net.dv8tion.jda.api.components.container.ContainerChildComponent;
import net.dv8tion.jda.api.components.mediagallery.MediaGallery;
import net.dv8tion.jda.api.components.mediagallery.MediaGalleryItem;
import net.dv8tion.jda.api.components.section.Section;
import net.dv8tion.jda.api.components.selections.SelectOption;
import net.dv8tion.jda.api.components.selections.StringSelectMenu;
import net.dv8tion.jda.api.components.separator.Separator;
import net.dv8tion.jda.api.components.textdisplay.TextDisplay;
import net.dv8tion.jda.api.components.thumbnail.Thumbnail;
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

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * {@code /xp} 랭킹: 컴포넌트로 만든 리더보드.
 * <p>
 * 순위가 내려갈수록 표시가 작아집니다. 1위는 XP 카드 이미지(한 장짜리 갤러리라 메시지 폭을 다 씀),
 * 2 · 3위는 프로필 사진이 붙은 두 줄, 4위부터는 한 줄씩입니다.
 * 카드를 여러 장 나란히 넣으면 Discord가 정사각형으로 잘라 버리므로 카드는 1위 한 장만 씁니다.
 * 기간과 페이지는 버튼 ID에 담으므로 봇이 재시작해도 예전 리더보드의 버튼이 그대로 동작합니다.
 * <ul>
 *   <li>{@code xplb:period:<유저ID>}: 기간 선택 메뉴</li>
 *   <li>{@code xplb:nav:<유저ID>:<기간>:<페이지>}: 그 페이지로 이동 (이전 · 다음)</li>
 *   <li>{@code xplb:page:<유저ID>}: 지금 페이지 표시 (누를 수 없음)</li>
 *   <li>{@code xplb:mine}: 누른 사람의 XP 카드를 그 사람에게만 보여 줌</li>
 * </ul>
 * {@code <유저ID>}는 리더보드를 연 사람입니다. "내 순위"가 그 사람 기준이라 기간 · 페이지는 그 사람만 바꿀 수 있습니다.
 */
public class XPLeaderboard extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(XPLeaderboard.class);
    private static final String FAILED = "랭킹을 불러오지 못했습니다. 잠시 후 다시 시도해주세요.";
    private static final String NOT_OWNER = "다른 사람이 연 리더보드는 넘길 수 없어요. `/xp`의 **랭킹**으로 직접 열어 주세요.";
    private static final String TITLE = "XP 리더보드";
    private static final int ACCENT = 0x5EE6A8;
    /** 유저를 찾지 못했을 때 쓰는 Discord 기본 프로필 사진 */
    private static final String DEFAULT_AVATAR = "https://cdn.discordapp.com/embed/avatars/0.png";

    private static final String PREFIX = "xplb:";
    private static final String PERIOD_MENU = PREFIX + "period:";
    private static final String NAV_BUTTON = PREFIX + "nav:";
    private static final String PAGE_BUTTON = PREFIX + "page:";
    private static final String MINE_BUTTON = PREFIX + "mine";

    /** 리더보드는 오래 걸릴 수 있어, 카드 요청이 그 뒤에서 기다리지 않도록 XP 카드와 따로 돌린다. */
    private static final ExecutorService RANKING_EXECUTOR = daemonPool(1, "xp-ranking");
    /** 한 페이지에 나오는 유저들의 프로필과 카드를 한꺼번에 준비하는 용도 */
    private static final ExecutorService FETCH_EXECUTOR = daemonPool(4, "xp-ranking-fetch");

    private static ExecutorService daemonPool(int size, String name) {
        AtomicInteger count = new AtomicInteger();
        return Executors.newFixedThreadPool(size, runnable -> {
            Thread thread = new Thread(runnable, name + "-" + count.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
    }

    /** {@code /xp} 랭킹 */
    static void show(SlashCommandInteractionEvent event) {
        User user = event.getUser();
        // 처음 쓰는 유저도 순위에 나오도록 먼저 등록한다.
        XPManager.userData(user);
        List<Player> players = players();
        JDA jda = event.getJDA();

        event.deferReply().queue();
        CompletableFuture
                .supplyAsync(() -> build(jda, players, Period.ALL, 0, user.getId()), RANKING_EXECUTOR)
                .orTimeout(40, TimeUnit.SECONDS)
                .whenComplete((message, error) -> {
                    if (error != null || message == null) {
                        LOGGER.error("XP 리더보드 생성 실패", error);
                        event.getHook().sendMessage(FAILED).queue();
                        return;
                    }
                    event.getHook().sendMessageComponents(message).useComponentsV2()
                            .setAllowedMentions(List.of()).queue();
                });
    }

    @Override
    public void onStringSelectInteraction(@NotNull StringSelectInteractionEvent event) {
        String id = event.getComponentId();
        if (!id.startsWith(PERIOD_MENU)) {
            return;
        }
        if (!isOwner(event, id.substring(PERIOD_MENU.length()))) {
            return;
        }
        // 기간을 바꾸면 순위가 달라지므로 첫 페이지부터 보여 준다.
        update(event, Period.fromKey(event.getValues().isEmpty() ? null : event.getValues().get(0)), 0);
    }

    @Override
    public void onButtonInteraction(@NotNull ButtonInteractionEvent event) {
        String id = event.getComponentId();
        if (id.equals(MINE_BUTTON)) {
            XP.showCard(event, false, true);
            return;
        }
        if (!id.startsWith(NAV_BUTTON)) {
            return;
        }
        // <유저ID>:<기간>:<페이지>
        String[] parts = id.substring(NAV_BUTTON.length()).split(":");
        if (parts.length != 3) {
            event.reply(FAILED).setEphemeral(true).queue();
            return;
        }
        if (!isOwner(event, parts[0])) {
            return;
        }
        int page;
        try {
            page = Integer.parseInt(parts[2]);
        } catch (NumberFormatException e) {
            page = 0;
        }
        update(event, Period.fromKey(parts[1]), page);
    }

    /** 리더보드를 연 사람이 아니면 안내하고 false를 돌려준다. */
    private static boolean isOwner(GenericComponentInteractionCreateEvent event, String ownerId) {
        if (event.getUser().getId().equals(ownerId)) {
            return true;
        }
        event.reply(NOT_OWNER).setEphemeral(true).queue();
        return false;
    }

    private static void update(GenericComponentInteractionCreateEvent event, Period period, int page) {
        User user = event.getUser();
        List<Player> players = players();
        JDA jda = event.getJDA();

        event.deferEdit().queue();
        CompletableFuture
                .supplyAsync(() -> build(jda, players, period, page, user.getId()), RANKING_EXECUTOR)
                .orTimeout(40, TimeUnit.SECONDS)
                .whenComplete((message, error) -> {
                    if (error != null || message == null) {
                        LOGGER.error("XP 리더보드 생성 실패", error);
                        event.getHook().sendMessage(FAILED).setEphemeral(true).queue();
                        return;
                    }
                    // 카드가 없는 페이지로 넘어가면 앞 페이지의 카드 이미지가 남지 않도록 첨부를 비운다.
                    // 컴포넌트에 넣은 이미지는 여기에 더해져 함께 올라간다.
                    event.getHook().editOriginalComponents(message).useComponentsV2()
                            .setAttachments(List.of())
                            .setAllowedMentions(List.of()).queue();
                });
    }

    /** 유저 데이터는 이벤트 스레드에서만 다루므로, 순위에 필요한 값을 여기서 읽어 복사한다. */
    private static List<Player> players() {
        List<Player> players = new ArrayList<>();
        for (UserData data : UserDataManager.getData().getAll()) {
            players.add(new Player(data.getId(), data.getName(), Math.max(1, data.getLevel()), data.getXP(),
                    data.getCardTheme(), data.getCardAccent(), data.isCardBanner()));
        }
        return players;
    }

    /**
     * 한 페이지에 나오는 한 명을 그릴 준비가 된 상태
     *
     * @param username  Discord 사용자명 (@ 없이). 유저를 찾지 못했으면 null
     * @param card      카드로 보여 줄 사람만 있음
     * @param avatarUrl 카드가 아닌 사람의 프로필 사진
     */
    private record Loaded(Ranked ranked, String displayName, @Nullable String username, @Nullable FileUpload card,
                          @Nullable String cardDescription, @Nullable String avatarUrl) {

        /**
         * 이름 뒤에 붙이는 멘션 (누르면 프로필이 열림). 유저를 찾지 못했으면 빈 문자열.
         * 메시지를 보낼 때 허용 멘션을 비우므로 알림은 가지 않는다.
         */
        String tag() {
            return username == null ? "" : " <@" + ranked.player().userId() + ">";
        }
    }

    /**
     * 리더보드 메시지를 만든다. DB 조회 · 유저 조회 · 카드 그리기를 하므로 이벤트 스레드 밖에서 부른다.
     *
     * @param page     보여 줄 페이지 (0부터). 범위를 벗어나면 가까운 페이지로 맞춘다
     * @param viewerId 리더보드를 연 사람 ("내 순위"의 기준)
     * @return 실패하면 null
     */
    private static @Nullable Container build(JDA jda, List<Player> players, Period period, int page, String viewerId) {
        try {
            LocalDate start = period.start(XPHistory.today());
            Map<String, Long> periodXp = null;
            if (start != null) {
                periodXp = XPHistory.totalsSince(start);
                if (periodXp == null) {
                    return null;
                }
            }
            List<Ranked> ranked = XPRanking.rank(players, periodXp);
            int pages = XPRanking.pageCount(ranked.size());
            int shownPage = Math.max(0, Math.min(page, pages - 1));
            List<Ranked> shown = XPRanking.page(ranked, shownPage);
            int cards = shownPage == 0 ? Math.min(XPRanking.CARDS, shown.size()) : 0;

            // 유저 조회와 프로필 사진 다운로드를 한 명씩 하면 오래 걸리므로 동시에 받는다.
            long now = System.currentTimeMillis();
            List<CompletableFuture<Loaded>> loading = new ArrayList<>();
            for (int i = 0; i < shown.size(); i++) {
                Ranked entry = shown.get(i);
                boolean asCard = i < cards;
                int position = i + 1;
                loading.add(CompletableFuture.supplyAsync(() -> load(jda, entry, asCard, now + "_" + position), FETCH_EXECUTOR));
            }
            // 한 명씩이 아니라 전체에 마감을 둔다. 부른 쪽의 제한 시간(40초)보다 먼저 끝나야 이 스레드가 다음 요청을 받을 수 있다.
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(35);
            List<Loaded> loaded = new ArrayList<>();
            for (CompletableFuture<Loaded> entry : loading) {
                loaded.add(entry.get(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS));
            }
            return message(period, shownPage, pages, ranked, loaded, cards, viewerId);
        } catch (Exception e) {
            LOGGER.error("XP 리더보드 생성 실패", e);
            return null;
        }
    }

    private static Loaded load(JDA jda, Ranked entry, boolean asCard, String fileKey) {
        Player player = entry.player();
        User user = retrieveUser(jda, player.userId());
        if (!asCard) {
            String name = user != null ? user.getEffectiveName() : player.name();
            return new Loaded(entry, name == null || name.isBlank() ? "알 수 없는 유저" : name,
                    user != null ? user.getName() : null, null, null,
                    user != null ? user.getEffectiveAvatarUrl() : DEFAULT_AVATAR);
        }
        try {
            // 카드에 적히는 순위는 지금 보고 있는 기간의 순위다.
            Snapshot snapshot = new Snapshot(player.userId(), player.name(), player.level(), player.xp(), entry.rank(),
                    player.theme(), player.accent(), player.banner());
            CardData data = XPCardLoader.load(snapshot, user, null);
            byte[] png = XPCardRenderer.png(XPCardRenderer.card(player.theme(), data));
            return new Loaded(entry, data.displayName(), data.username(), FileUpload.fromData(png, "xp_ranking_" + fileKey + ".png"),
                    data.displayName() + "의 XP 카드: " + entry.rank() + "위, 레벨 " + data.level(), null);
        } catch (Exception e) {
            throw new IllegalStateException("리더보드 카드 생성 실패: user=" + player.userId(), e);
        }
    }

    private static Container message(Period period, int page, int pages, List<Ranked> ranked, List<Loaded> loaded,
                                     int cards, String viewerId) {
        List<ContainerChildComponent> children = new ArrayList<>();
        children.add(TextDisplay.of("## " + TITLE));

        String range = "";
        if (!loaded.isEmpty()) {
            int first = XPRanking.pageOffset(page) + 1;
            range = page == 0 ? " · TOP " + loaded.size() : " · " + first + "–" + (first + loaded.size() - 1) + "위";
        }
        children.add(TextDisplay.of("-# " + period.label + range));

        if (loaded.isEmpty()) {
            children.add(TextDisplay.of("아직 순위에 오른 유저가 없어요."));
        }
        String plus = period == Period.ALL ? "" : "+";
        // 1위: 한 장짜리 갤러리라 메시지 폭을 다 쓴다.
        for (int i = 0; i < cards; i++) {
            children.add(MediaGallery.of(galleryItem(loaded.get(i))));
        }
        // 2 · 3위: 프로필 사진이 붙은 두 줄. 바로 위 순위와의 차이도 적는다.
        int profiles = page == 0 ? Math.min(loaded.size(), cards + XPRanking.PROFILES) : cards;
        boolean viewerInProfiles = false;
        for (int i = cards; i < profiles; i++) {
            Loaded entry = loaded.get(i);
            Ranked rankedEntry = entry.ranked();
            boolean own = rankedEntry.player().userId().equals(viewerId);
            viewerInProfiles |= own;
            StringBuilder text = new StringBuilder("### #").append(rankedEntry.rank()).append(' ')
                    .append(MarkdownSanitizer.escape(entry.displayName())).append(entry.tag())
                    .append(own ? " (나)" : "")
                    .append("\n레벨 **").append(rankedEntry.player().level()).append("** · **")
                    .append(plus).append(CardData.number(rankedEntry.score())).append(" XP**");
            // 첫 페이지라 페이지 안의 위치가 전체에서의 위치와 같다.
            Ranked ahead = XPRanking.ahead(ranked, i);
            if (ahead != null) {
                text.append(" · ").append(ahead.rank()).append("위까지 ")
                        .append(CardData.number(ahead.score() - rankedEntry.score()));
            }
            children.add(Section.of(
                    Thumbnail.fromUrl(entry.avatarUrl()).withDescription(entry.displayName() + "의 프로필 사진"),
                    TextDisplay.of(text.toString())));
        }
        if (loaded.size() > profiles) {
            if (profiles > 0) {
                children.add(Separator.createDivider(Separator.Spacing.SMALL));
            }
            StringBuilder rows = new StringBuilder();
            for (int i = profiles; i < loaded.size(); i++) {
                Loaded entry = loaded.get(i);
                Ranked rankedEntry = entry.ranked();
                if (rows.length() > 0) {
                    rows.append('\n');
                }
                rows.append("**#").append(rankedEntry.rank()).append(' ')
                        .append(MarkdownSanitizer.escape(entry.displayName()))
                        .append(rankedEntry.player().userId().equals(viewerId) ? " (나)" : "").append("**")
                        .append(entry.tag())
                        .append(" · LV ").append(rankedEntry.player().level())
                        .append(" · ").append(plus)
                        .append(CardData.number(rankedEntry.score())).append(" XP");
            }
            children.add(TextDisplay.of(rows.toString()));
        }
        // 연 사람이 2 · 3위 줄에 있으면 순위와 차이가 이미 적혀 있으므로 따로 적지 않는다.
        if (!viewerInProfiles) {
            children.add(TextDisplay.of("-# " + XPRanking.ownLine(ranked, viewerId, period != Period.ALL)));
        }

        StringSelectMenu.Builder menu = StringSelectMenu.create(PERIOD_MENU + viewerId).setPlaceholder("기간");
        for (Period option : Period.values()) {
            menu.addOptions(SelectOption.of("기간: " + option.label, option.key).withDefault(option == period));
        }
        children.add(ActionRow.of(menu.build()));

        String state = viewerId + ":" + period.key + ":";
        children.add(ActionRow.of(
                Button.secondary(NAV_BUTTON + state + (page - 1), "이전").withDisabled(page <= 0),
                Button.secondary(PAGE_BUTTON + viewerId, (page + 1) + " / " + pages + " 페이지").asDisabled(),
                Button.primary(NAV_BUTTON + state + (page + 1), "다음").withDisabled(page >= pages - 1),
                Button.secondary(MINE_BUTTON, "내 카드 보기")));
        return Container.of(children).withAccentColor(ACCENT);
    }

    private static MediaGalleryItem galleryItem(Loaded entry) {
        return MediaGalleryItem.fromFile(entry.card()).withDescription(entry.cardDescription());
    }

    /** Discord에서 유저를 찾는다. 탈퇴했거나 조회에 실패하면 null (저장된 이름만으로 보여 준다) */
    private static @Nullable User retrieveUser(JDA jda, String userId) {
        try {
            return jda.retrieveUserById(userId).submit().get(5, TimeUnit.SECONDS);
        } catch (Exception e) {
            LOGGER.warn("리더보드용 유저 조회 실패: user={} {}", userId, e.toString());
            return null;
        }
    }
}
