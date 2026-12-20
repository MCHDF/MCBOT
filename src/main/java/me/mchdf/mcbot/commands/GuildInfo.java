package me.mchdf.mcbot.commands;

import me.mchdf.mcbot.guild.card.GuildCardData;
import me.mchdf.mcbot.guild.card.GuildCardRenderer;
import me.mchdf.mcbot.xp.card.XPCardRenderer;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.components.container.Container;
import net.dv8tion.jda.api.components.container.ContainerChildComponent;
import net.dv8tion.jda.api.components.mediagallery.MediaGallery;
import net.dv8tion.jda.api.components.mediagallery.MediaGalleryItem;
import net.dv8tion.jda.api.components.textdisplay.TextDisplay;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.utils.FileUpload;
import net.dv8tion.jda.api.utils.ImageFormat;
import net.dv8tion.jda.api.utils.ImageProxy;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * /guild-info: 서버 카드 이미지 한 장과 카드에 없는 숫자 몇 줄을 보여줍니다.
 */
public class GuildInfo extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(GuildInfo.class);

    private static final Color ACCENT = Color.decode("#5EE6B0");
    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter CREATED = DateTimeFormatter.ofPattern("yyyy년 M월 d일");
    private static final int TIMEOUT_SECONDS = 5;
    private static final String FAILED = "길드 정보를 불러오지 못했어요. 잠시 후 다시 시도해주세요.";

    /** 부스트 레벨 1 · 2 · 3에 필요한 부스트 횟수 */
    private static final int[] BOOST_THRESHOLDS = {2, 7, 14};

    /** 카드 생성(Discord 조회 · 이미지 다운로드 · 렌더링)이 다른 이벤트 처리를 막지 않도록 따로 돌린다. */
    private static final ExecutorService CARD_EXECUTOR = daemonPool(2, "guild-card");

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
        if (!event.getName().equals("guild-info")) {
            return;
        }
        final Guild GUILD = event.getGuild();
        final Member VIEWER = event.getMember();
        if (GUILD == null || VIEWER == null) {
            event.reply("이 명령어는 서버에서만 사용할 수 있습니다.").setEphemeral(true).queue();
            return;
        }
        // 접속 인원 조회와 이미지 다운로드가 3초를 넘길 수 있어 먼저 응답을 예약한다.
        event.deferReply(true).queue();
        CompletableFuture
                .supplyAsync(() -> buildMessage(GUILD, VIEWER), CARD_EXECUTOR)
                .orTimeout(20, TimeUnit.SECONDS)
                .whenComplete((message, error) -> {
                    if (error != null || message == null) {
                        LOGGER.error("길드 정보 생성 실패 (guild {})", GUILD.getId(), error);
                        event.getHook().sendMessage(FAILED).queue();
                        return;
                    }
                    event.getHook().sendMessageComponents(message).useComponentsV2()
                            .setAllowedMentions(List.of()).queue();
                });
    }

    private static Container buildMessage(Guild guild, Member viewer) {
        // 명령어를 쓴 멤버가 볼 수 있는 채널만 센다. 전체 개수를 보여주면 숨겨진 채널이 몇 개인지 드러난다.
        int channels = (int) guild.getChannels().stream()
                .filter(channel -> channel.getType() != ChannelType.CATEGORY)
                .filter(channel -> viewer.hasPermission(channel, Permission.VIEW_CHANNEL))
                .count();
        int tier = Math.max(0, guild.getBoostTier().getKey());
        ImageProxy icon = guild.getIcon(ImageFormat.PNG);
        ImageProxy banner = guild.getBanner(ImageFormat.PNG);

        GuildCardData data = new GuildCardData(
                guild.getName(),
                subtitle(guild.getTimeCreated(), ownerName(guild)),
                guild.getMemberCount(),
                onlineCount(guild),
                channels,
                tier,
                icon == null ? null : download(icon, 256, "아이콘", guild),
                banner == null ? null : download(banner, 1024, "배너", guild));

        byte[] png;
        try {
            png = XPCardRenderer.png(GuildCardRenderer.card(data));
        } catch (Exception e) {
            throw new IllegalStateException("서버 카드를 그리지 못함", e);
        }
        // 이름이 같으면 Discord가 예전 이미지를 보여 줄 수 있어 매번 다른 이름으로 올린다.
        FileUpload file = FileUpload.fromData(png, "guild_card_" + guild.getId() + "_" + System.currentTimeMillis() + ".png");

        List<ContainerChildComponent> children = new ArrayList<>();
        children.add(MediaGallery.of(MediaGalleryItem.fromFile(file).withDescription(altText(data))));
        String description = guild.getDescription();
        if (description != null && !description.isBlank()) {
            children.add(TextDisplay.of(description));
        }
        int emojiSlots = guild.getMaxEmojis() * 2;
        children.add(TextDisplay.of(countsLine(roleCount(guild), guild.getEmojis().size(), emojiSlots, guild.getStickers().size())
                + "\n" + boostLine(guild.getBoostCount(), tier)));
        children.add(TextDisplay.of("-# ID " + guild.getId() + " · 인증 수준 " + verificationLabel(guild.getVerificationLevel())));

        List<Button> links = new ArrayList<>();
        if (guild.getIconUrl() != null) {
            links.add(Button.link(guild.getIconUrl() + "?size=1024", "아이콘 원본"));
        }
        if (guild.getBannerUrl() != null) {
            links.add(Button.link(guild.getBannerUrl() + "?size=1024", "배너 원본"));
        }
        if (!links.isEmpty()) {
            children.add(ActionRow.of(links));
        }
        return Container.of(children).withAccentColor(ACCENT);
    }

    /** 접속 중 인원 (Discord가 주는 근사값). 가져오지 못하면 null */
    private static @Nullable Integer onlineCount(Guild guild) {
        try {
            return guild.retrieveMetaData().submit().get(TIMEOUT_SECONDS, TimeUnit.SECONDS).getApproximatePresences();
        } catch (Exception e) {
            LOGGER.warn("길드 접속 인원 조회 실패 (guild {}): {}", guild.getId(), e.toString());
            return null;
        }
    }

    /** 소유자의 서버 표시 이름. 가져오지 못하면 null */
    private static @Nullable String ownerName(Guild guild) {
        try {
            return guild.retrieveOwner().submit().get(TIMEOUT_SECONDS, TimeUnit.SECONDS).getEffectiveName();
        } catch (Exception e) {
            LOGGER.warn("길드 소유자 조회 실패 (guild {}): {}", guild.getId(), e.toString());
            return null;
        }
    }

    private static @Nullable BufferedImage download(ImageProxy image, int size, String what, Guild guild) {
        try (InputStream in = image.download(size).get(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            return ImageIO.read(in);
        } catch (Exception e) {
            LOGGER.warn("서버 카드용 {}을 불러오지 못함 (guild {}): {}", what, guild.getId(), e.toString());
            return null;
        }
    }

    /** @everyone은 모든 서버에 있는 기본 역할이라 세지 않는다 (/info의 역할 목록과 같은 기준). */
    private static int roleCount(Guild guild) {
        Role everyone = guild.getPublicRole();
        return (int) guild.getRoles().stream().filter(role -> !role.equals(everyone)).count();
    }

    // ------------------------------------------------------------------ 문구

    /** 카드의 이름 아래 한 줄. 예: "2026년 3월 14일 개설 · 소유자 하늘고래" */
    static String subtitle(OffsetDateTime created, @Nullable String ownerName) {
        String line = created.atZoneSameInstant(ZONE).format(CREATED) + " 개설";
        return ownerName == null || ownerName.isBlank() ? line : line + " · 소유자 " + ownerName;
    }

    /** 예: "**역할** 18개 · **이모지** 42 / 300 · **스티커** 6개" */
    static String countsLine(int roles, int emojis, int emojiSlots, int stickers) {
        return "**역할** " + roles + "개 · **이모지** " + emojis + " / " + emojiSlots + " · **스티커** " + stickers + "개";
    }

    /** 예: "**부스트** 9회 · 레벨 3까지 5회". 다음 레벨이 없거나 이미 채웠으면 횟수만 보여준다. */
    static String boostLine(int boosts, int tier) {
        String line = "**부스트** " + boosts + "회";
        if (tier >= BOOST_THRESHOLDS.length) {
            return line + " · 최고 레벨";
        }
        int remaining = BOOST_THRESHOLDS[Math.max(0, tier)] - boosts;
        return remaining > 0 ? line + " · 레벨 " + (Math.max(0, tier) + 1) + "까지 " + remaining + "회" : line;
    }

    static String verificationLabel(Guild.VerificationLevel level) {
        return switch (level) {
            case NONE -> "없음";
            case LOW -> "낮음";
            case MEDIUM -> "보통";
            case HIGH -> "높음";
            case VERY_HIGH -> "매우 높음";
            default -> "알 수 없음";
        };
    }

    /** 화면 낭독기용 카드 설명 */
    private static String altText(GuildCardData data) {
        String online = data.online() == null ? "" : ", 온라인 " + data.online() + "명";
        return data.name() + " 서버 카드: 멤버 " + data.members() + "명" + online + ", 채널 " + data.channels() + "개";
    }
}
