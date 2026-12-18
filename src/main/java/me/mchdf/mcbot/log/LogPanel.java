package me.mchdf.mcbot.log;

import java.awt.Color;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.database.query.LogConfigs;
import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import me.mchdf.mcbot.log.LogConfig.CategorySettings;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.components.container.Container;
import net.dv8tion.jda.api.components.container.ContainerChildComponent;
import net.dv8tion.jda.api.components.section.Section;
import net.dv8tion.jda.api.components.selections.EntitySelectMenu;
import net.dv8tion.jda.api.components.selections.SelectOption;
import net.dv8tion.jda.api.components.selections.StringSelectMenu;
import net.dv8tion.jda.api.components.separator.Separator;
import net.dv8tion.jda.api.components.textdisplay.TextDisplay;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.IMentionable;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.EntitySelectInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.GenericComponentInteractionCreateEvent;
import net.dv8tion.jda.api.events.interaction.component.StringSelectInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.requests.RestAction;

/**
 * /log setup - 로그 채널 설정 패널 (Components V2)
 * <p>
 * 패널에서 바꾼 내용은 관리자별 임시 설정(초안)에 쌓이고, <b>저장</b>을 눌러야 DB와 봇에 반영됩니다.
 * 저장할 때 패널을 연 뒤 다른 곳에서 설정이 바뀌었으면 덮어쓰지 않습니다.
 * <p>
 * 컴포넌트 ID는 모두 {@code log:} 접두사를 사용합니다.
 * <ul>
 *     <li>메인: {@code log:toggle:<카테고리>}, {@code log:detail}, {@code log:default}, {@code log:save}, {@code log:test}, {@code log:reset}</li>
 *     <li>세부: {@code log:chpick}, {@code log:catch}, {@code log:usedefault}, {@code log:chcancel}, {@code log:events},
 *     {@code log:exclude}, {@code log:bots}, {@code log:back}</li>
 * </ul>
 */
public class LogPanel extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(LogPanel.class);

    private static final String COMMAND = "log";
    private static final String SUBCOMMAND = "setup";
    private static final String PREFIX = "log:";
    private static final String TOGGLE_PREFIX = PREFIX + "toggle:";

    private static final Color ACCENT = new Color(0x3FC1B0);
    /** 상호작용 토큰 수명(15분)에 맞춘 초안 보관 시간 */
    private static final Duration SESSION_TTL = Duration.ofMinutes(15);

    private static final Map<Permission, String> PERMISSION_NAMES = Map.of(
            Permission.VIEW_CHANNEL, "채널 보기",
            Permission.MESSAGE_SEND, "메시지 보내기",
            Permission.MESSAGE_EMBED_LINKS, "링크 첨부",
            Permission.MESSAGE_ATTACH_FILES, "파일 첨부"
    );

    /** 관리자별 초안. 키: {@code 길드ID:유저ID} */
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    private static final class Session {
        /** 패널을 열거나 마지막으로 저장했을 때의 설정 (저장 충돌 확인용) */
        LogConfig base;
        LogConfig draft;
        /** 세부 설정 중인 카테고리, null이면 메인 패널 */
        @Nullable LogCategory detail;
        /** 세부 설정에서 채널 선택 메뉴를 펼쳤는지 */
        boolean pickingChannel;
        Instant touched = Instant.now();

        Session(LogConfig config) {
            this.base = config;
            this.draft = config;
        }

        boolean dirty() {
            return !draft.equals(base);
        }
    }

    // ------------------------------------------------------------------ slash command

    @Override
    public void onSlashCommandInteraction(@NotNull SlashCommandInteractionEvent event) {
        if (!event.getName().equals(COMMAND) || !SUBCOMMAND.equals(event.getSubcommandName())) return;

        Guild guild = event.getGuild();
        GuildData data = guild == null ? null : GuildDataManager.getData().fromGuild(guild);
        if (guild == null || data == null) {
            event.reply("서버 정보를 불러오지 못했어요. 잠시 후 다시 시도해 주세요.").setEphemeral(true).queue();
            return;
        }

        purgeExpired();
        Session session = new Session(data.getLogConfig());
        sessions.put(key(guild, event.getUser()), session);
        event.replyComponents(render(guild, session, null)).useComponentsV2().setEphemeral(true).queue();
    }

    // ------------------------------------------------------------------ components

    @Override
    public void onButtonInteraction(@NotNull ButtonInteractionEvent event) {
        String id = event.getComponentId();
        if (!id.startsWith(PREFIX)) return;
        Session session = session(event);
        if (session == null) return;
        Guild guild = Objects.requireNonNull(event.getGuild());

        if (id.startsWith(TOGGLE_PREFIX)) {
            LogCategory category = LogCategory.fromKey(id.substring(TOGGLE_PREFIX.length()));
            if (category != null) {
                CategorySettings settings = session.draft.get(category);
                session.draft = session.draft.with(category, settings.withEnabled(!settings.enabled()));
            }
            edit(event, guild, session, null);
            return;
        }

        switch (id) {
            case PREFIX + "save" -> save(event, guild, session);
            case PREFIX + "test" -> sendTestLogs(event, guild, session);
            case PREFIX + "reset" -> {
                session.draft = LogConfig.defaults();
                session.detail = null;
                session.pickingChannel = false;
                edit(event, guild, session, "모든 설정을 초기화했어요. **저장**을 눌러야 적용돼요.");
            }
            case PREFIX + "chpick" -> {
                session.pickingChannel = true;
                edit(event, guild, session, null);
            }
            case PREFIX + "usedefault" -> {
                updateDetail(session, settings -> settings.withChannel(null));
                session.pickingChannel = false;
                edit(event, guild, session, null);
            }
            case PREFIX + "chcancel" -> {
                session.pickingChannel = false;
                edit(event, guild, session, null);
            }
            case PREFIX + "bots" -> {
                if (session.detail != null && session.detail.botsToggleable) {
                    updateDetail(session, settings -> settings.withIgnoreBots(!settings.ignoreBots()));
                }
                edit(event, guild, session, null);
            }
            case PREFIX + "back" -> {
                session.detail = null;
                session.pickingChannel = false;
                edit(event, guild, session, null);
            }
            default -> edit(event, guild, session, null);
        }
    }

    @Override
    public void onStringSelectInteraction(@NotNull StringSelectInteractionEvent event) {
        String id = event.getComponentId();
        if (!id.startsWith(PREFIX)) return;
        Session session = session(event);
        if (session == null) return;
        Guild guild = Objects.requireNonNull(event.getGuild());

        switch (id) {
            case PREFIX + "detail" -> {
                session.detail = LogCategory.fromKey(event.getValues().get(0));
                session.pickingChannel = false;
            }
            case PREFIX + "events" -> {
                Set<LogEvent> events = EnumSet.noneOf(LogEvent.class);
                for (String value : event.getValues()) {
                    LogEvent logEvent = LogEvent.fromKey(value);
                    if (logEvent != null && logEvent.category == session.detail) events.add(logEvent);
                }
                updateDetail(session, settings -> settings.withEvents(events));
            }
            default -> {
            }
        }
        edit(event, guild, session, null);
    }

    @Override
    public void onEntitySelectInteraction(@NotNull EntitySelectInteractionEvent event) {
        String id = event.getComponentId();
        if (!id.startsWith(PREFIX)) return;
        Session session = session(event);
        if (session == null) return;
        Guild guild = Objects.requireNonNull(event.getGuild());

        switch (id) {
            case PREFIX + "default" -> {
                List<TextChannel> channels = event.getMentions().getChannels(TextChannel.class);
                session.draft = session.draft.withDefaultChannel(channels.isEmpty() ? null : channels.get(0).getIdLong());
            }
            case PREFIX + "catch" -> {
                List<TextChannel> channels = event.getMentions().getChannels(TextChannel.class);
                if (!channels.isEmpty()) {
                    long channelId = channels.get(0).getIdLong();
                    updateDetail(session, settings -> settings.withChannel(channelId));
                    session.pickingChannel = false;
                }
            }
            case PREFIX + "exclude" -> {
                Set<Long> excluded = new LinkedHashSet<>();
                for (IMentionable value : event.getValues()) excluded.add(value.getIdLong());
                updateDetail(session, settings -> settings.withExcludedChannels(excluded));
            }
            default -> {
            }
        }
        edit(event, guild, session, null);
    }

    // ------------------------------------------------------------------ actions

    private void save(ButtonInteractionEvent event, Guild guild, Session session) {
        GuildData data = GuildDataManager.getData().fromGuild(guild);
        if (data == null) {
            edit(event, guild, session, "❌ 서버 정보를 불러오지 못했어요.");
            return;
        }
        if (!data.getLogConfig().equals(session.base)) {
            edit(event, guild, session, "⚠️ 패널을 연 뒤 다른 곳에서 로그 설정이 바뀌었어요. 덮어쓰지 않도록 저장을 멈췄어요. `/log setup`을 다시 열어 주세요.");
            return;
        }
        if (!session.dirty()) {
            edit(event, guild, session, "바뀐 내용이 없어요.");
            return;
        }
        List<String> problems = validate(guild, session.draft);
        if (!problems.isEmpty()) {
            edit(event, guild, session, "⚠️ 저장하지 못했어요.\n" + problems.stream().map(p -> "- " + p).collect(Collectors.joining("\n")));
            return;
        }
        if (!LogConfigs.save(guild.getIdLong(), session.draft, event.getUser().getIdLong())) {
            edit(event, guild, session, "❌ 저장하지 못했어요. 잠시 후 다시 시도해 주세요.");
            return;
        }
        data.setLogConfig(session.draft);
        session.base = session.draft;
        session.detail = null;
        session.pickingChannel = false;
        LOGGER.info("로그 설정 저장 (guild {}, by {}) - {}", guild.getId(), event.getUser().getId(), session.draft);
        edit(event, guild, session, "✅ 저장했어요.");
    }

    /**
     * 켜진 카테고리마다, 지금 패널의 설정(저장 전이어도)으로 정해진 채널에 고른 이벤트의 로그 카드를
     * 실제와 같은 모양으로 보냅니다. 예시 작성자·멤버는 버튼을 누른 관리자이고, 카드 아래에 테스트 표시가 붙습니다.
     */
    private void sendTestLogs(ButtonInteractionEvent event, Guild guild, Session session) {
        Member member = event.getMember();
        if (member == null) return;
        LogConfig draft = session.draft;
        String footer = "-# 🧪 테스트 로그 · " + event.getUser().getAsMention() + " 님이 /log setup에서 보낸 예시예요"
                + (session.dirty() ? " · 아직 저장하지 않은 설정이에요" : "");

        List<LogCategory> targets = new ArrayList<>();
        List<LogTestCards.Cards> built = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        boolean anyEnabled = false;
        for (LogCategory category : LogCategory.values()) {
            CategorySettings settings = draft.get(category);
            if (!settings.enabled()) continue;
            anyEnabled = true;
            String problem = channelProblem(guild, draft, category);
            if (problem != null) {
                problems.add(problem);
                continue;
            }
            LogTestCards.Cards cards = LogTestCards.build(category, settings.events(), member, event.getGuildChannel(), footer);
            cards.skipped().forEach(reason -> problems.add("**" + category.label + "** · " + reason));
            if (cards.cards().isEmpty()) {
                if (settings.events().isEmpty()) {
                    problems.add("**" + category.label + "**: 기록할 이벤트를 하나 이상 골라 주세요.");
                }
                continue;
            }
            targets.add(category);
            built.add(cards);
        }
        if (!anyEnabled) {
            edit(event, guild, session, "켜진 카테고리가 없어요. 카테고리를 켠 뒤 다시 눌러 주세요.");
            return;
        }
        if (targets.isEmpty()) {
            edit(event, guild, session, "⚠️ 테스트 로그를 보낼 수 있는 카테고리가 없어요.\n" + bullets(problems));
            return;
        }

        List<RestAction<Integer>> sends = new ArrayList<>();
        for (int i = 0; i < targets.size(); i++) {
            TextChannel channel = Objects.requireNonNull(guild.getTextChannelById(Objects.requireNonNull(draft.channelIdFor(targets.get(i)))));
            sends.add(sendInOrder(channel, built.get(i).cards()));
        }

        event.deferEdit().queue();
        RestAction.allOf(sends).queue(sent -> {
            List<String> lines = new ArrayList<>();
            for (int i = 0; i < targets.size(); i++) {
                LogCategory category = targets.get(i);
                int total = built.get(i).cards().size();
                String mention = "<#" + draft.channelIdFor(category) + ">";
                int ok = sent.get(i);
                lines.add(ok == total
                        ? "✅ **" + category.label + "** → " + mention + " · 카드 " + total + "개"
                        : "❌ **" + category.label + "** → " + mention + " · " + total + "개 중 " + (total - ok) + "개 전송 실패");
            }
            lines.addAll(problems.stream().map(p -> "⚠️ " + p).toList());
            event.getHook().editOriginalComponents(render(guild, session, "테스트 로그를 보냈어요.\n" + String.join("\n", lines)))
                    .useComponentsV2().queue();
        });
    }

    /**
     * 카드를 순서대로 하나씩 보냅니다. 중간에 실패해도 나머지는 계속 보냅니다.
     *
     * @return 보낸 카드 수
     */
    private static RestAction<Integer> sendInOrder(TextChannel channel, List<Container> cards) {
        RestAction<Integer> chain = LogCards.send(channel, cards.get(0)).mapToResult().map(r -> r.isSuccess() ? 1 : 0);
        for (Container card : cards.subList(1, cards.size())) {
            chain = chain.flatMap(sent -> LogCards.send(channel, card).mapToResult().map(r -> sent + (r.isSuccess() ? 1 : 0)));
        }
        return chain;
    }

    /** 저장 전 확인: 켜진 카테고리마다 쓸 수 있는 채널이 있어야 함 */
    private static List<String> validate(Guild guild, LogConfig config) {
        List<String> problems = new ArrayList<>();
        if (config.defaultChannelId() != null && guild.getTextChannelById(config.defaultChannelId()) == null) {
            problems.add("기본 로그 채널을 찾을 수 없어요. 다시 골라 주세요.");
        }
        for (LogCategory category : LogCategory.values()) {
            CategorySettings settings = config.get(category);
            if (!settings.enabled()) continue;
            if (settings.events().isEmpty()) {
                problems.add("**" + category.label + "**: 기록할 이벤트를 하나 이상 골라 주세요.");
            }
            String problem = channelProblem(guild, config, category);
            if (problem != null) problems.add(problem);
        }
        return problems;
    }

    /** 카테고리가 기록할 채널에 문제가 있으면 설명, 없으면 null */
    private static @Nullable String channelProblem(Guild guild, LogConfig config, LogCategory category) {
        Long channelId = config.channelIdFor(category);
        if (channelId == null) {
            return "**" + category.label + "**: 기록할 채널이 없어요. 기본 로그 채널을 고르거나 세부 설정에서 채널을 지정해 주세요.";
        }
        TextChannel channel = guild.getTextChannelById(channelId);
        if (channel == null) {
            return "**" + category.label + "**: 로그 채널을 찾을 수 없어요.";
        }
        Set<Permission> missing = missingPermissions(guild, channel, category);
        if (!missing.isEmpty()) {
            return "**" + category.label + "**: 봇에게 " + channel.getAsMention() + " 채널의 **" + names(missing) + "** 권한이 없어요.";
        }
        return null;
    }

    // ------------------------------------------------------------------ render

    private static Container render(Guild guild, Session session, @Nullable String notice) {
        return session.detail == null ? mainPanel(guild, session, notice) : detailPanel(guild, session, session.detail, notice);
    }

    private static Container mainPanel(Guild guild, Session session, @Nullable String notice) {
        LogConfig draft = session.draft;
        List<ContainerChildComponent> children = new ArrayList<>();

        children.add(TextDisplay.of("## 로그 채널 설정\n"
                + "-# 켜진 카테고리 " + draft.enabledCount() + "개 · 버튼을 눌러 켜고 끌 수 있어요"
                + (session.dirty() ? " · ✏️ 저장하지 않은 변경이 있어요" : "")));
        if (notice != null) {
            children.add(TextDisplay.of(quote(notice)));
        }
        children.add(Separator.createDivider(Separator.Spacing.SMALL));

        for (LogCategory category : LogCategory.values()) {
            CategorySettings settings = draft.get(category);
            Button toggle = settings.enabled()
                    ? Button.success(TOGGLE_PREFIX + category.key, "켜짐")
                    : Button.secondary(TOGGLE_PREFIX + category.key, "꺼짐");
            children.add(Section.of(toggle, TextDisplay.of(
                    "**" + category.label + "** → " + target(guild, draft, category) + "\n"
                            + "-# " + eventSummary(settings))));
        }
        children.add(Separator.createDivider(Separator.Spacing.SMALL));

        StringSelectMenu.Builder detail = StringSelectMenu.create(PREFIX + "detail")
                .setPlaceholder("세부 설정할 카테고리 선택…");
        for (LogCategory category : LogCategory.values()) {
            detail.addOption(category.label, category.key, eventSummary(draft.get(category)));
        }
        children.add(ActionRow.of(detail.build()));

        EntitySelectMenu.Builder defaultChannel = EntitySelectMenu.create(PREFIX + "default", EntitySelectMenu.SelectTarget.CHANNEL)
                .setChannelTypes(ChannelType.TEXT)
                .setRequiredRange(0, 1)
                .setPlaceholder("기본 로그 채널 선택");
        TextChannel current = draft.defaultChannelId() == null ? null : guild.getTextChannelById(draft.defaultChannelId());
        if (current != null) {
            defaultChannel.setDefaultValues(EntitySelectMenu.DefaultValue.from(current));
        }
        children.add(ActionRow.of(defaultChannel.build()));

        children.add(ActionRow.of(
                Button.primary(PREFIX + "save", "저장").withDisabled(!session.dirty()),
                Button.secondary(PREFIX + "test", "테스트 로그 보내기"),
                Button.danger(PREFIX + "reset", "초기화")
        ));

        return Container.of(children).withAccentColor(ACCENT);
    }

    private static Container detailPanel(Guild guild, Session session, LogCategory category, @Nullable String notice) {
        LogConfig draft = session.draft;
        CategorySettings settings = draft.get(category);
        List<ContainerChildComponent> children = new ArrayList<>();

        children.add(TextDisplay.of("## " + category.label + " 로그\n"
                + "-# 로그 채널 설정 › " + category.label
                + (settings.enabled() ? "" : " · 꺼져 있어요 (메인 패널에서 켜야 기록돼요)")
                + (session.dirty() ? " · ✏️ 저장하지 않은 변경이 있어요" : "")));
        if (notice != null) {
            children.add(TextDisplay.of(quote(notice)));
        }

        children.add(Section.of(
                Button.secondary(PREFIX + "chpick", "채널 변경"),
                TextDisplay.of("로그 채널 " + detailChannelLine(guild, draft, category))));
        if (session.pickingChannel) {
            EntitySelectMenu.Builder pick = EntitySelectMenu.create(PREFIX + "catch", EntitySelectMenu.SelectTarget.CHANNEL)
                    .setChannelTypes(ChannelType.TEXT)
                    .setPlaceholder(category.label + " 로그를 남길 채널 선택");
            TextChannel current = settings.channelId() == null ? null : guild.getTextChannelById(settings.channelId());
            if (current != null) {
                pick.setDefaultValues(EntitySelectMenu.DefaultValue.from(current));
            }
            children.add(ActionRow.of(pick.build()));
            children.add(ActionRow.of(
                    Button.secondary(PREFIX + "usedefault", "기본 채널 사용").withDisabled(settings.channelId() == null),
                    Button.secondary(PREFIX + "chcancel", "취소")));
        }
        children.add(Separator.createDivider(Separator.Spacing.SMALL));

        List<LogEvent> available = category.events();
        children.add(TextDisplay.of("**기록할 이벤트** · " + settings.events().size() + "개 선택"));
        StringSelectMenu.Builder events = StringSelectMenu.create(PREFIX + "events")
                .setRequiredRange(1, available.size())
                .setPlaceholder("기록할 이벤트 선택");
        for (LogEvent logEvent : available) {
            events.addOptions(SelectOption.of(logEvent.label, logEvent.key)
                    .withDescription(logEvent.description)
                    .withDefault(settings.events().contains(logEvent)));
        }
        children.add(ActionRow.of(events.build()));

        if (category.supportsExclusions()) {
            children.add(TextDisplay.of("**제외할 채널**\n-# 이 채널에서 일어난 일은 기록하지 않아요"));
            EntitySelectMenu.Builder exclude = EntitySelectMenu.create(PREFIX + "exclude", EntitySelectMenu.SelectTarget.CHANNEL)
                    .setChannelTypes(category.exclusionChannelTypes())
                    .setRequiredRange(0, 25)
                    .setPlaceholder("채널 추가…");
            List<EntitySelectMenu.DefaultValue> defaults = new ArrayList<>();
            for (long channelId : settings.excludedChannels()) {
                GuildChannel channel = guild.getGuildChannelById(channelId);
                if (channel != null && defaults.size() < 25) defaults.add(EntitySelectMenu.DefaultValue.from(channel));
            }
            if (!defaults.isEmpty()) {
                exclude.setDefaultValues(defaults);
            }
            children.add(ActionRow.of(exclude.build()));
        }

        Button bots = settings.ignoreBots()
                ? Button.success(PREFIX + "bots", "켜짐")
                : Button.secondary(PREFIX + "bots", "꺼짐");
        children.add(Section.of(bots.withDisabled(!category.botsToggleable),
                TextDisplay.of("**" + category.botsTitle + "**\n-# " + category.botsHint)));

        children.add(ActionRow.of(
                Button.secondary(PREFIX + "back", "뒤로"),
                Button.primary(PREFIX + "save", "저장").withDisabled(!session.dirty())));

        return Container.of(children).withAccentColor(ACCENT);
    }

    /** 메인 패널의 "카테고리 → 채널" 오른쪽 */
    private static String target(Guild guild, LogConfig config, LogCategory category) {
        if (!config.get(category).enabled()) {
            return "사용 안 함";
        }
        Long channelId = config.channelIdFor(category);
        if (channelId == null) {
            return "⚠️ 채널 없음";
        }
        TextChannel channel = guild.getTextChannelById(channelId);
        if (channel == null) {
            return "⚠️ 찾을 수 없는 채널";
        }
        Set<Permission> missing = missingPermissions(guild, channel, category);
        return channel.getAsMention()
                + (config.get(category).channelId() == null ? " (기본)" : "")
                + (missing.isEmpty() ? "" : " ⚠️ 권한 부족: " + names(missing));
    }

    private static String detailChannelLine(Guild guild, LogConfig config, LogCategory category) {
        Long own = config.get(category).channelId();
        Long channelId = own != null ? own : config.defaultChannelId();
        if (channelId == null) {
            return "⚠️ 없음\n-# 채널을 지정하거나 메인 패널에서 기본 로그 채널을 골라 주세요";
        }
        TextChannel channel = guild.getTextChannelById(channelId);
        if (channel == null) {
            return "⚠️ 찾을 수 없는 채널 (`" + channelId + "`)";
        }
        Set<Permission> missing = missingPermissions(guild, channel, category);
        return "**" + channel.getAsMention() + "**"
                + (own == null ? " (기본 채널)" : "")
                + (missing.isEmpty() ? "" : "\n-# ⚠️ 봇 권한 부족: " + names(missing));
    }

    private static String eventSummary(CategorySettings settings) {
        if (settings.events().isEmpty()) {
            return "선택한 이벤트 없음";
        }
        return settings.events().stream().map(e -> e.shortLabel).collect(Collectors.joining(", "));
    }

    // ------------------------------------------------------------------ helpers

    /** 초안을 찾습니다. 없으면(만료, 봇 재시작) 안내하고 null. */
    private @Nullable Session session(GenericComponentInteractionCreateEvent event) {
        purgeExpired();
        Guild guild = event.getGuild();
        Session session = guild == null ? null : sessions.get(key(guild, event.getUser()));
        if (session == null) {
            event.reply("설정 패널이 만료되었어요. `/log setup`을 다시 입력해 주세요.").setEphemeral(true).queue();
            return null;
        }
        session.touched = Instant.now();
        return session;
    }

    private void purgeExpired() {
        Instant limit = Instant.now().minus(SESSION_TTL);
        sessions.values().removeIf(session -> session.touched.isBefore(limit));
    }

    private static void updateDetail(Session session, java.util.function.UnaryOperator<CategorySettings> change) {
        if (session.detail == null) return;
        session.draft = session.draft.with(session.detail, change.apply(session.draft.get(session.detail)));
    }

    private static void edit(GenericComponentInteractionCreateEvent event, Guild guild, Session session, @Nullable String notice) {
        event.editComponents(render(guild, session, notice)).useComponentsV2().queue();
    }

    private static String key(Guild guild, User user) {
        return guild.getId() + ":" + user.getId();
    }

    private static Set<Permission> missingPermissions(Guild guild, TextChannel channel, LogCategory category) {
        Set<Permission> missing = EnumSet.noneOf(Permission.class);
        for (Permission permission : category.requiredPermissions()) {
            if (!guild.getSelfMember().hasPermission(channel, permission)) {
                missing.add(permission);
            }
        }
        return missing;
    }

    private static String names(Set<Permission> permissions) {
        return permissions.stream()
                .map(permission -> PERMISSION_NAMES.getOrDefault(permission, permission.getName()))
                .collect(Collectors.joining(", "));
    }

    private static String quote(String text) {
        return "> " + text.replace("\n", "\n> ");
    }

    private static String bullets(List<String> lines) {
        return lines.stream().map(line -> "- " + line).collect(Collectors.joining("\n"));
    }
}
