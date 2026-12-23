package me.mchdf.mcbot.commands;

import java.awt.Color;
import java.lang.management.ManagementFactory;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDAInfo;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.components.container.Container;
import net.dv8tion.jda.api.components.container.ContainerChildComponent;
import net.dv8tion.jda.api.components.mediagallery.MediaGallery;
import net.dv8tion.jda.api.components.mediagallery.MediaGalleryItem;
import net.dv8tion.jda.api.components.section.Section;
import net.dv8tion.jda.api.components.selections.StringSelectMenu;
import net.dv8tion.jda.api.components.separator.Separator;
import net.dv8tion.jda.api.components.textdisplay.TextDisplay;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.SelfUser;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.StringSelectInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.commands.Command;
import org.jetbrains.annotations.NotNull;

/**
 * /about - 봇 소개 카드 (Components V2)
 * <p>
 * 컴포넌트 ID는 모두 {@code about:} 접두사를 사용합니다.
 * <ul>
 *     <li>{@code about:try:<기능>} - 주요 기능 "써 보기" 버튼</li>
 *     <li>{@code about:category} - 명령어 카테고리 선택 메뉴</li>
 * </ul>
 */
public class About extends ListenerAdapter {

    private static final String PREFIX = "about:";
    private static final String TRY_PREFIX = PREFIX + "try:";
    private static final String CATEGORY_MENU = PREFIX + "category";

    private static final Color ACCENT = new Color(255, 192, 235);
    private static final String POLICY_URL = "https://github.com/MCHDF/MCBOT-Policy";

    /** 초대 링크에 포함할 권한 (현재 기능 기준 최소 권한) */
    private static final Permission[] INVITE_PERMISSIONS = {
            Permission.VIEW_CHANNEL,
            Permission.MESSAGE_SEND,
            Permission.MESSAGE_SEND_IN_THREADS,
            Permission.MESSAGE_EMBED_LINKS,
            Permission.MESSAGE_ATTACH_FILES,
            Permission.MESSAGE_HISTORY,
            Permission.MESSAGE_MANAGE,
            Permission.VIEW_AUDIT_LOGS,
            Permission.MANAGE_CHANNEL,
            Permission.MANAGE_ROLES, // 티켓 채널의 권한 설정(MANAGE_PERMISSIONS와 같은 비트)과 대시보드의 역할 만들기
            Permission.MANAGE_THREADS,
            Permission.CREATE_PUBLIC_THREADS,
            Permission.CREATE_PRIVATE_THREADS
    };

    /** 봇을 서버에 추가하는 주소 (/about 버튼과 관리 홈페이지가 함께 씀) */
    public static String inviteUrl(JDA jda) {
        return jda.getInviteUrl(INVITE_PERMISSIONS);
    }

    /** 주요 기능 섹션 */
    private enum Feature {
        XP("xp", "🏆", "채팅할수록 쌓이는 경험치로 랭킹과 레벨 카드를 확인할 수 있습니다.",
                List.of("xp"),
                "옵션에서 **랭킹**, **카드**, **카드 수정** 중 하나를 선택해주세요.\n"
                        + "- **랭킹** : XP 순위를 표시합니다. 기간(전체 · 이번 달 · 이번 주)을 고르고 페이지를 넘길 수 있습니다.\n"
                        + "- **카드** : 내 레벨과 경험치가 담긴 카드 이미지를 생성합니다.\n"
                        + "- **카드 수정** : 카드의 테마, 강조 색, 배경을 바꿉니다. (나만 보이는 메시지로 열립니다)"),
        GAME("game", "🎲", "가위바위보, 주사위, 러시안룰렛으로 가볍게 즐길 수 있습니다.",
                List.of("rps", "dice", "roulette"),
                "아래 명령어를 입력하면 바로 게임이 시작됩니다.\n"
                        + "- 버튼은 게임을 시작한 사람만 누를 수 있습니다."),
        LOG("log", "📝", "입퇴장 · 메시지 · 보이스 기록을 원하는 채널에 남길 수 있습니다.",
                List.of("log"),
                "카테고리를 켜고 채널을 선택한 뒤 **저장**하면 기록이 시작됩니다.\n"
                        + "- 서버 **관리자** 권한이 필요합니다.");

        final String key;
        final String emoji;
        final String description;
        final List<String> commands;
        final String guide;

        Feature(String key, String emoji, String description, List<String> commands, String guide) {
            this.key = key;
            this.emoji = emoji;
            this.description = description;
            this.commands = commands;
            this.guide = guide;
        }

        static Feature fromKey(String key) {
            for (Feature feature : values()) {
                if (feature.key.equals(key)) return feature;
            }
            return null;
        }
    }

    /** 명령어 목록 카테고리 */
    private enum Category {
        UTIL("util", "🧰", "유틸리티", "핑, 유저 · 서버 정보 등",
                List.of("ping", "about", "info", "guild-info")),
        FUN("fun", "🎲", "재미", "XP, 미니게임 등",
                List.of("xp", "love", "rps", "dice", "roulette", "c")),
        MANAGE("manage", "🛡️", "관리", "로그, 멤버 수 채널 등",
                List.of("log", "countch-manager"));

        final String key;
        final String emoji;
        final String label;
        final String description;
        final List<String> commands;

        Category(String key, String emoji, String label, String description, List<String> commands) {
            this.key = key;
            this.emoji = emoji;
            this.label = label;
            this.description = description;
            this.commands = commands;
        }

        static Category fromKey(String key) {
            for (Category category : values()) {
                if (category.key.equals(key)) return category;
            }
            return null;
        }
    }

    // ------------------------------------------------------------------ events

    @Override
    public void onSlashCommandInteraction(@NotNull SlashCommandInteractionEvent event) {
        if (!event.getName().equals("about")) return;

        JDA jda = event.getJDA();
        jda.getSelfUser().retrieveProfile()
                .map(User.Profile::getBannerUrl)
                .onErrorMap(error -> null)
                .and(jda.retrieveCommands(), (bannerUrl, commands) -> buildCard(jda, bannerUrl, toMap(commands)))
                .queue(
                        card -> event.replyComponents(card).useComponentsV2().setEphemeral(true).queue(),
                        error -> event.reply("정보를 불러오지 못했습니다. 잠시 후 다시 시도해주세요.").setEphemeral(true).queue()
                );
    }

    @Override
    public void onButtonInteraction(@NotNull ButtonInteractionEvent event) {
        if (!event.getComponentId().startsWith(TRY_PREFIX)) return;

        Feature feature = Feature.fromKey(event.getComponentId().substring(TRY_PREFIX.length()));
        if (feature == null) return;

        event.getJDA().retrieveCommands().queue(list -> {
            Map<String, Command> commands = toMap(list);
            String body = "### " + feature.emoji + " " + mentions(commands, feature.commands) + "\n" + feature.guide;
            event.replyComponents(Container.of(TextDisplay.of(body)).withAccentColor(ACCENT))
                    .useComponentsV2().setEphemeral(true).queue();
        });
    }

    @Override
    public void onStringSelectInteraction(@NotNull StringSelectInteractionEvent event) {
        if (!event.getComponentId().equals(CATEGORY_MENU)) return;

        Category category = Category.fromKey(event.getValues().get(0));
        if (category == null) return;

        event.getJDA().retrieveCommands().queue(list -> {
            Map<String, Command> commands = toMap(list);
            StringBuilder body = new StringBuilder("### " + category.emoji + " " + category.label + " 명령어\n");
            for (String name : category.commands) {
                Command command = commands.get(name);
                if (command == null) continue;
                body.append("- ").append(mention(command))
                        .append(" · ").append(command.getDescription()).append('\n');
            }
            event.replyComponents(Container.of(TextDisplay.of(body.toString().strip())).withAccentColor(ACCENT))
                    .useComponentsV2().setEphemeral(true).queue();
        });
    }

    // ------------------------------------------------------------------ card

    private static Container buildCard(JDA jda, String bannerUrl, Map<String, Command> commands) {
        SelfUser self = jda.getSelfUser();
        List<ContainerChildComponent> children = new ArrayList<>();

        // 배너 (봇 프로필에 배너가 있을 때만)
        if (bannerUrl != null) {
            children.add(MediaGallery.of(MediaGalleryItem.fromUrl(bannerUrl + "?size=1024")));
        }

        // 인사 + 초대 버튼
        children.add(Section.of(
                Button.link(inviteUrl(jda), "서버에 추가").withEmoji(Emoji.fromUnicode("➕")),
                TextDisplay.of("## 👋 안녕하세요, " + self.getName() + "입니다\n"
                        + "소소한 유틸리티와 미니게임, 서버 관리 기능을 한곳에서 제공하는 디스코드 봇입니다.")
        ));
        children.add(Separator.createDivider(Separator.Spacing.SMALL));

        // 버전 + 통계
        long guilds = jda.getGuildCache().size();
        long members = jda.getGuildCache().stream().mapToLong(Guild::getMemberCount).sum();
        children.add(TextDisplay.of(
                "`" + version() + " · JDA " + JDAInfo.VERSION + " · Java " + Runtime.version().feature() + "`\n"
                        + "서버 **" + String.format("%,d", guilds) + "**곳 · "
                        + "멤버 **" + String.format("%,d", members) + "**명 · "
                        + "가동 **" + uptime() + "** · "
                        + "핑 **" + jda.getGatewayPing() + "**ms"
        ));
        children.add(Separator.createDivider(Separator.Spacing.SMALL));

        // 주요 기능
        children.add(TextDisplay.of("### 주요 기능"));
        for (Feature feature : Feature.values()) {
            children.add(Section.of(
                    Button.secondary(TRY_PREFIX + feature.key, "써 보기"),
                    TextDisplay.of(feature.emoji + " " + mentions(commands, feature.commands) + "\n"
                            + "-# " + feature.description)
            ));
        }

        // 카테고리별 명령어 목록
        StringSelectMenu.Builder menu = StringSelectMenu.create(CATEGORY_MENU)
                .setPlaceholder("명령어 전체 목록 보기 (카테고리 선택)");
        for (Category category : Category.values()) {
            menu.addOption(category.label, category.key, category.description, Emoji.fromUnicode(category.emoji));
        }
        children.add(ActionRow.of(menu.build()));
        children.add(Separator.createDivider(Separator.Spacing.SMALL));

        // 링크
        List<Button> links = new ArrayList<>();
        if (Config.SUPPORT_URL != null && !Config.SUPPORT_URL.isBlank()) {
            links.add(Button.link(Config.SUPPORT_URL, "지원 서버").withEmoji(Emoji.fromUnicode("💬")));
        }
        links.add(Button.link(POLICY_URL, "개인정보 처리방침").withEmoji(Emoji.fromUnicode("📄")));
        children.add(ActionRow.of(links));

        // 푸터
        String owner = Main.owner != null ? Main.owner.getName() : "알 수 없음";
        children.add(TextDisplay.of("-# 개발 · " + owner
                + " · <t:" + self.getTimeCreated().toEpochSecond() + ":D> 생"
                + " · 갱신 <t:" + Instant.now().getEpochSecond() + ":R>"));

        return Container.of(children).withAccentColor(ACCENT);
    }

    // ------------------------------------------------------------------ helpers

    private static Map<String, Command> toMap(List<Command> commands) {
        return commands.stream()
                .collect(Collectors.toMap(Command::getName, Function.identity(), (a, b) -> a, LinkedHashMap::new));
    }

    /** 등록된 명령어는 클릭 가능한 멘션으로, 없으면 일반 텍스트로 표시 */
    private static String mentions(Map<String, Command> commands, List<String> names) {
        return names.stream()
                .map(name -> commands.containsKey(name) ? mention(commands.get(name)) : "`/" + name + "`")
                .collect(Collectors.joining(" "));
    }

    /** 하위 명령어가 있으면 상위 명령어 멘션은 눌러도 실행되지 않으므로 하위 명령어를 멘션 */
    private static String mention(Command command) {
        if (command.getSubcommands().isEmpty()) {
            return command.getAsMention();
        }
        return command.getSubcommands().stream()
                .map(Command.Subcommand::getAsMention)
                .collect(Collectors.joining(" "));
    }

    private static String version() {
        String version = About.class.getPackage().getImplementationVersion();
        return version != null ? "v" + version : "dev";
    }

    private static String uptime() {
        Duration up = Duration.ofMillis(ManagementFactory.getRuntimeMXBean().getUptime());
        if (up.toDays() > 0) return up.toDays() + "일 " + up.toHoursPart() + "시간";
        if (up.toHours() > 0) return up.toHours() + "시간 " + up.toMinutesPart() + "분";
        return Math.max(1, up.toMinutes()) + "분";
    }
}
