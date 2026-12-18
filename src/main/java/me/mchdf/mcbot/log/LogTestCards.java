package me.mchdf.mcbot.log;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import me.mchdf.mcbot.log.LogCards.CardFile;
import me.mchdf.mcbot.log.LogCards.MessageEdit;
import net.dv8tion.jda.api.components.container.Container;
import net.dv8tion.jda.api.components.container.ContainerChildComponent;
import net.dv8tion.jda.api.components.textdisplay.TextDisplay;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.GuildVoiceState;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.middleman.AudioChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.utils.FileUpload;

/**
 * /log setup의 "테스트 로그 보내기"용 예시 카드.
 * <p>
 * 실제 로그와 같은 {@link LogCards} 카드를 버튼을 누른 관리자와 지금 채널을 예시로 만들고,
 * 실제 기록과 헷갈리지 않도록 카드 맨 아래에 테스트 표시를 붙입니다.
 */
final class LogTestCards {

    /** 테스트 수정 카드의 메시지 ID. "수정 기록" 버튼이 이 값을 보면 테스트라고 안내함 */
    static final long TEST_MESSAGE_ID = 0;

    private static final String SAMPLE_CONTENT = "로그 테스트용 예시 메시지예요. 실제로 삭제된 메시지가 아니에요.";

    private LogTestCards() {
    }

    /** 만든 카드와, 만들지 못한 이벤트의 이유 */
    record Cards(List<Container> cards, List<String> skipped) {
    }

    /**
     * 카테고리에서 고른 이벤트마다 예시 카드를 만듭니다 (이벤트 정의 순서대로).
     *
     * @param member  버튼을 누른 관리자 (예시 작성자 · 멤버)
     * @param channel 패널을 연 채널 (예시 메시지 채널)
     * @param footer  테스트 표시 줄
     */
    static Cards build(LogCategory category, Set<LogEvent> events, Member member, GuildChannel channel, String footer) {
        List<Container> cards = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        for (LogEvent event : category.events()) {
            if (!events.contains(event)) continue;
            Container card = card(event, member, channel);
            if (card == null) {
                skipped.add(event.label + ": 서버에 음성 채널이 없어 건너뛰었어요");
            } else {
                cards.add(markAsTest(card, footer));
            }
        }
        return new Cards(cards, skipped);
    }

    private static @Nullable Container card(LogEvent event, Member member, GuildChannel channel) {
        OffsetDateTime createdAt = OffsetDateTime.now().minusMinutes(5);
        return switch (event) {
            case MESSAGE_DELETE -> LogCards.messageDeleted(channel, member.getIdLong(), member.getUser(), null,
                    SAMPLE_CONTENT, List.of(), createdAt, 1,
                    List.of(new CardFile(textFile("예시_첨부.txt", "로그 테스트용 예시 첨부파일이에요.\n"), false, false)),
                    0, List.of());
            case MESSAGE_UPDATE -> LogCards.messageUpdated(channel, member.getUser(), TEST_MESSAGE_ID,
                    new MessageEdit(true, "로그 테스트용 예시 메시지예요.", SAMPLE_CONTENT.replace("삭제된", "수정된"), 1,
                            null, 0, List.of(), 0, List.of(), List.of()),
                    createdAt, OffsetDateTime.now(), channel.getJumpUrl());
            case MESSAGE_BULK_DELETE -> LogCards.messagesBulkDeleted(channel, 2, List.of(member.getIdLong()),
                    textFile("삭제된메시지_테스트.txt", "로그 테스트용 예시예요. 실제로 삭제된 메시지가 아니에요.\n\n"
                            + "[" + member.getUser().getName() + "] 예시 메시지 1\n"
                            + "[" + member.getUser().getName() + "] 예시 메시지 2\n"),
                    0, 0);
            case MEMBER_JOIN -> LogCards.memberJoined(member);
            case MEMBER_LEAVE -> LogCards.memberLeft(member.getGuild(), member.getUser(), member);
            case VOICE_JOIN, VOICE_LEAVE, VOICE_MOVE -> voiceCard(event, member);
        };
    }

    private static @Nullable Container voiceCard(LogEvent event, Member member) {
        List<AudioChannel> channels = voiceChannels(member);
        if (channels.isEmpty()) return null;
        AudioChannel first = channels.get(0);
        return switch (event) {
            case VOICE_JOIN -> LogCards.voiceJoined(member, first);
            case VOICE_LEAVE -> LogCards.voiceLeft(member, first);
            default -> LogCards.voiceMoved(member, first, channels.get(channels.size() > 1 ? 1 : 0));
        };
    }

    /** 관리자가 들어가 있는 음성 채널을 먼저, 나머지는 서버 순서대로 (최대 2개) */
    private static List<AudioChannel> voiceChannels(Member member) {
        Guild guild = member.getGuild();
        List<AudioChannel> channels = new ArrayList<>();
        GuildVoiceState state = member.getVoiceState();
        AudioChannel current = state != null ? state.getChannel() : null;
        if (current != null) channels.add(current);
        for (AudioChannel channel : guild.getVoiceChannels()) {
            if (channels.size() >= 2) break;
            if (!channels.contains(channel)) channels.add(channel);
        }
        return channels;
    }

    private static FileUpload textFile(String name, String text) {
        return FileUpload.fromData(text.getBytes(StandardCharsets.UTF_8), name);
    }

    private static Container markAsTest(Container card, String footer) {
        List<ContainerChildComponent> children = new ArrayList<>(card.getComponents());
        children.add(TextDisplay.of(footer));
        Container marked = Container.of(children);
        return card.getAccentColor() != null ? marked.withAccentColor(card.getAccentColor()) : marked;
    }
}
