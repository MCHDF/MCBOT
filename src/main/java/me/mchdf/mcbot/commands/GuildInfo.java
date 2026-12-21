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
                        sendFailure(event);
                        return;
                    }
                    // 보내다 실패해도 "생각 중" 상태로 남지 않도록 안내 문구라도 보낸다.
                    try {
                        event.getHook().sendMessageComponents(message).useComponentsV2()
                                .setAllowedMentions(List.of())
                                .queue(null, failure -> {
                                    LOGGER.error("길드 정보 전송 실패 (guild {})", GUILD.getId(), failure);
                                    sendFailure(event);
                                });
                    } catch (RuntimeException e) {
                        LOGGER.error("길드 정보 전송 실패 (guild {})", GUILD.getId(), e);
                        sendFailure(event);
                    }
                });
    }

    private static void sendFailure(SlashCommandInteractionEvent event) {
        event.getHook().sendMessage(FAILED).queue(null,
                failure -> LOGGER.warn("길드 정보 실패 안내 전송 실패: {}", failure.toString()));
    }

    private static Container buildMessage(Guild guild, Member viewer) {
        // 명령어를 쓴 멤버가 볼 수 있는 채널만 센다. 전체 개수를 보여주면 숨겨진 채널이 몇 개인지 드러난다.
        int channels = (int) guild.getChannels().stream()
                .filter(channel -> channel.getType() != ChannelType.CATEGORY)
                .filter(channel -> viewer.hasPermission(channel, Permission.VIEW_CHANNEL))
                .count();
        int tier = Math.max(0, guild.getBoostTier().getKey());
        // 움직이는 그림(webp · gif)은 ImageIO가 읽지 못할 수 있어 PNG로 받는다.
        ImageProxy icon = guild.getIcon(ImageFormat.PNG);
        ImageProxy banner = guild.getBanner(ImageFormat.PNG);

        // 네 가지 조회는 서로 상관이 없으므로 한꺼번에 시작해 두고 차례로 기다린다 (합쳐서 5초 남짓).
        CompletableFuture<Guild.MetaData> metaRequest = guild.retrieveMetaData().submit();
        CompletableFuture<Member> ownerRequest = guild.retrieveOwner().submit();
        CompletableFuture<InputStream> iconRequest = icon == null ? null : icon.download(256);
        CompletableFuture<InputStream> bannerRequest = banner == null ? null : banner.download(1024);

        Guild.MetaData meta = await(metaRequest, "접속 인원", guild);
        Member owner = await(ownerRequest, "소유자", guild);
        GuildCardData data = new GuildCardData(
                guild.getName(),
                subtitle(guild.getTimeCreated(), owner == null ? null : owner.getEffectiveName()),
                guild.getMemberCount(),
                meta == null ? null : meta.getApproximatePresences(),
                channels,
                tier,
                image(iconRequest, "아이콘", guild),
                image(bannerRequest, "배너", guild));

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

        // 원본 링크는 움직이는 그림이면 움직이는 형식 그대로 연다. 크기는 JDA가 주소에 맞게 붙인다.
        List<Button> links = new ArrayList<>();
        ImageProxy iconOriginal = guild.getIcon();
        if (iconOriginal != null) {
            links.add(Button.link(iconOriginal.getUrl(1024), "아이콘 원본"));
        }
        ImageProxy bannerOriginal = guild.getBanner();
        if (bannerOriginal != null) {
            links.add(Button.link(bannerOriginal.getUrl(1024), "배너 원본"));
        }
        if (!links.isEmpty()) {
            children.add(ActionRow.of(links));
        }
        return Container.of(children).withAccentColor(ACCENT);
    }

    /** 조회 결과를 기다린다. 가져오지 못하면 null (그 값만 빼고 카드를 그린다) */
    private static @Nullable <T> T await(CompletableFuture<T> request, String what, Guild guild) {
        try {
            return request.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            LOGGER.warn("길드 {} 조회 실패 (guild {}): {}", what, guild.getId(), e.toString());
            return null;
        }
    }

    private static @Nullable BufferedImage image(@Nullable CompletableFuture<InputStream> request, String what, Guild guild) {
        if (request == null) {
            return null;
        }
        try (InputStream in = request.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            return ImageIO.read(in);
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            LOGGER.warn("서버 카드용 {} 그림을 불러오지 못함 (guild {}): {}", what, guild.getId(), e.toString());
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
