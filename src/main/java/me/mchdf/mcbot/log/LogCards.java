package me.mchdf.mcbot.log;

import java.awt.Color;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.components.container.Container;
import net.dv8tion.jda.api.components.container.ContainerChildComponent;
import net.dv8tion.jda.api.components.filedisplay.FileDisplay;
import net.dv8tion.jda.api.components.section.Section;
import net.dv8tion.jda.api.components.separator.Separator;
import net.dv8tion.jda.api.components.textdisplay.TextDisplay;
import net.dv8tion.jda.api.components.thumbnail.Thumbnail;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.middleman.AudioChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.requests.restaction.MessageCreateAction;
import net.dv8tion.jda.api.utils.FileUpload;

/**
 * 로그 채널에 남기는 카드 (Components V2).
 * <p>
 * 이벤트마다 강조선 색을 달리해 로그 채널을 훑을 때 종류가 한눈에 보이게 합니다.
 * 본문에 들어간 멘션으로 알림이 가지 않도록 {@link #send}는 멘션을 모두 막습니다.
 * <p>
 * 카드의 "사용자 정보" 버튼({@code logcard:user:<유저ID>})도 여기서 처리합니다.
 */
public class LogCards extends ListenerAdapter {

    private static final String USER_INFO_PREFIX = "logcard:user:";

    private static final Color DELETE = new Color(0xF23F43);
    private static final Color UPDATE = new Color(0xF0B232);
    private static final Color JOIN = new Color(0x23A55A);
    private static final Color LEAVE = new Color(0x80848E);
    private static final Color MOVE = new Color(0x5865F2);

    /** 메시지 하나의 텍스트 합계 제한(4000자)을 넘지 않도록 본문 길이를 나눔 */
    private static final int CONTENT_LIMIT = 1500;
    private static final int HISTORY_LIMIT = 800;

    /** 카드를 보냅니다. 멘션 알림은 보내지 않습니다. */
    public static MessageCreateAction send(TextChannel logChannel, Container card) {
        return logChannel.sendMessageComponents(card).useComponentsV2().setAllowedMentions(List.of());
    }

    // ------------------------------------------------------------------ message

    /**
     * 메시지 삭제
     *
     * @param author      작성자 (조회 실패 시 null)
     * @param deleter     감사 로그에서 찾은 삭제한 사람 (본인 삭제 · 찾지 못함이면 null)
     * @param uploaded    카드 뒤에 이어서 올릴 첨부 수
     * @param skipped     올리지 못한 첨부 설명
     */
    public static Container messageDeleted(GuildChannel channel, long authorId, @Nullable User author, @Nullable User deleter,
                                           @Nullable String content, List<String> revisions, OffsetDateTime createdAt,
                                           int uploaded, List<String> skipped) {
        List<ContainerChildComponent> children = new ArrayList<>();
        children.add(header(author, "메시지 삭제됨",
                "작성자 <@" + authorId + "> · 채널 " + channel.getAsMention()));
        children.add(Separator.createDivider(Separator.Spacing.SMALL));
        children.add(TextDisplay.of(quoteBlock(content, CONTENT_LIMIT)));
        if (!revisions.isEmpty()) {
            children.add(TextDisplay.of("**수정 전 내용**\n" + truncate(numbered(revisions), HISTORY_LIMIT)));
        }
        if (uploaded > 0) {
            children.add(TextDisplay.of("-# 📎 첨부 " + uploaded + "개는 아래에 이어서 올려요"));
        }
        if (!skipped.isEmpty()) {
            children.add(TextDisplay.of("-# 올리지 못한 첨부: " + truncate(String.join(", ", skipped), 500)));
        }
        children.add(TextDisplay.of("-# "
                + (deleter != null ? "삭제한 사람 " + deleter.getAsMention() + " · " : "")
                + "작성 " + timestamp(createdAt.toInstant(), 'f') + " · 삭제 " + timestamp(Instant.now(), 't')));
        children.add(ActionRow.of(
                userInfoButton(authorId),
                Button.link(channel.getJumpUrl(), "채널로 이동")));
        return Container.of(children).withAccentColor(DELETE);
    }

    /** 메시지 대량 삭제. 전체 내용은 txt 파일로 카드 안에 붙입니다. */
    public static Container messagesBulkDeleted(GuildChannel channel, int count, Collection<Long> authorIds,
                                                FileUpload transcript, int attachments, int skippedAttachments) {
        String authors = authorIds.stream().map(id -> "<@" + id + ">").collect(Collectors.joining(" "));
        List<ContainerChildComponent> children = new ArrayList<>();
        children.add(TextDisplay.of("### 메시지 " + count + "개 대량 삭제\n"
                + "채널 " + channel.getAsMention() + " · 작성자 " + truncate(authors, 1000)));
        children.add(Separator.createDivider(Separator.Spacing.SMALL));
        children.add(FileDisplay.fromFile(transcript));
        children.add(TextDisplay.of("-# "
                + (attachments > 0 ? "첨부 " + attachments + "개"
                + (skippedAttachments > 0 ? " (올리지 못함 " + skippedAttachments + "개, txt 참고)" : "") + " · " : "")
                + "삭제 " + timestamp(Instant.now(), 't')));
        children.add(ActionRow.of(Button.link(channel.getJumpUrl(), "채널로 이동")));
        return Container.of(children).withAccentColor(DELETE);
    }

    public static Container messageUpdated(GuildChannel channel, User author, @Nullable String before, @Nullable String after,
                                           OffsetDateTime createdAt, OffsetDateTime editedAt, String jumpUrl) {
        return Container.of(
                header(author, "메시지 수정됨", "작성자 " + author.getAsMention() + " · 채널 " + channel.getAsMention()),
                Separator.createDivider(Separator.Spacing.SMALL),
                TextDisplay.of("**수정 전**\n" + quoteBlock(before, CONTENT_LIMIT)),
                TextDisplay.of("**수정 후**\n" + quoteBlock(after, CONTENT_LIMIT)),
                TextDisplay.of("-# 작성 " + timestamp(createdAt.toInstant(), 'f') + " · 수정 " + timestamp(editedAt.toInstant(), 't')),
                ActionRow.of(
                        userInfoButton(author.getIdLong()),
                        Button.link(jumpUrl, "메시지로 이동"))
        ).withAccentColor(UPDATE);
    }

    // ------------------------------------------------------------------ member

    public static Container memberJoined(Member member) {
        User user = member.getUser();
        return Container.of(header(user, "멤버 입장",
                member.getAsMention() + " · " + String.format("%,d", member.getGuild().getMemberCount()) + "번째 멤버"
                        + " · 계정 생성 " + timestamp(user.getTimeCreated().toInstant(), 'R'),
                identity(user))
        ).withAccentColor(JOIN);
    }

    /** @param member 퇴장 전 멤버 정보 (캐시에 없었으면 null) */
    public static Container memberLeft(Guild guild, User user, @Nullable Member member) {
        return Container.of(header(user, "멤버 퇴장",
                user.getAsMention()
                        + (member != null ? " · 가입 " + timestamp(member.getTimeJoined().toInstant(), 'R') : "")
                        + " · 남은 멤버 " + String.format("%,d", guild.getMemberCount()) + "명",
                identity(user))
        ).withAccentColor(LEAVE);
    }

    // ------------------------------------------------------------------ voice

    public static Container voiceJoined(Member member, AudioChannel channel) {
        return Container.of(header(member.getUser(), "음성 채널 입장",
                member.getAsMention() + " → " + channel.getAsMention(), identity(member.getUser()))
        ).withAccentColor(JOIN);
    }

    public static Container voiceLeft(Member member, AudioChannel channel) {
        return Container.of(header(member.getUser(), "음성 채널 퇴장",
                member.getAsMention() + " · " + channel.getAsMention() + "에서 나감", identity(member.getUser()))
        ).withAccentColor(LEAVE);
    }

    public static Container voiceMoved(Member member, AudioChannel from, AudioChannel to) {
        return Container.of(header(member.getUser(), "음성 채널 이동",
                member.getAsMention() + " · " + from.getAsMention() + " → " + to.getAsMention(), identity(member.getUser()))
        ).withAccentColor(MOVE);
    }

    // ------------------------------------------------------------------ "사용자 정보" 버튼

    @Override
    public void onButtonInteraction(@NotNull ButtonInteractionEvent event) {
        if (!event.getComponentId().startsWith(USER_INFO_PREFIX)) return;
        Guild guild = event.getGuild();
        long userId;
        try {
            userId = Long.parseLong(event.getComponentId().substring(USER_INFO_PREFIX.length()));
        } catch (NumberFormatException e) {
            return;
        }
        if (guild == null) return;

        event.deferReply(true).queue();
        event.getJDA().retrieveUserById(userId).queue(
                user -> event.getHook().sendMessageComponents(userInfo(guild, user, guild.getMemberById(userId)))
                        .useComponentsV2().setAllowedMentions(List.of()).queue(),
                error -> event.getHook().sendMessage("사용자를 찾을 수 없어요. (탈퇴했거나 삭제된 계정일 수 있어요)").queue());
    }

    private static Container userInfo(Guild guild, User user, @Nullable Member member) {
        List<ContainerChildComponent> children = new ArrayList<>();
        children.add(Section.of(Thumbnail.fromUrl(user.getEffectiveAvatarUrl()),
                TextDisplay.of("### " + (member != null ? member.getEffectiveName() : user.getEffectiveName())),
                TextDisplay.of(user.getAsMention() + " · `" + user.getName() + "` · `" + user.getId() + "`"
                        + (user.isBot() ? " · 🤖 봇" : ""))));
        children.add(Separator.createDivider(Separator.Spacing.SMALL));

        StringBuilder body = new StringBuilder()
                .append("**계정 생성** ").append(timestamp(user.getTimeCreated().toInstant(), 'D'))
                .append(" (").append(timestamp(user.getTimeCreated().toInstant(), 'R')).append(")\n");
        if (member != null) {
            body.append("**서버 가입** ").append(timestamp(member.getTimeJoined().toInstant(), 'D'))
                    .append(" (").append(timestamp(member.getTimeJoined().toInstant(), 'R')).append(")\n");
            if (member.isTimedOut() && member.getTimeOutEnd() != null) {
                body.append("**타임아웃** ").append(timestamp(member.getTimeOutEnd().toInstant(), 'R')).append(" 해제\n");
            }
            List<Role> roles = member.getRoles();
            body.append("**역할** ").append(roles.isEmpty() ? "없음" : roles.stream().limit(20)
                    .map(Role::getAsMention).collect(Collectors.joining(" "))
                    + (roles.size() > 20 ? " 외 " + (roles.size() - 20) + "개" : ""));
        } else {
            body.append("-# 지금은 ").append(guild.getName()).append(" 서버의 멤버가 아니에요");
        }
        children.add(TextDisplay.of(body.toString().strip()));
        return Container.of(children).withAccentColor(MOVE);
    }

    // ------------------------------------------------------------------ helpers

    /** 아바타 썸네일이 있는 머리말. 사용자를 모르면 썸네일 없이 글자만 */
    private static ContainerChildComponent header(@Nullable User user, String title, String meta, String... more) {
        List<TextDisplay> texts = new ArrayList<>();
        texts.add(TextDisplay.of("### " + title));
        texts.add(TextDisplay.of(meta));
        for (String line : more) texts.add(TextDisplay.of(line));
        if (user == null) {
            return TextDisplay.of(texts.stream().map(TextDisplay::getContent).collect(Collectors.joining("\n")));
        }
        return Section.of(Thumbnail.fromUrl(user.getEffectiveAvatarUrl()), texts);
    }

    private static String identity(User user) {
        return "-# " + user.getName() + " · `" + user.getId() + "`" + (user.isBot() ? " · 🤖 봇" : "");
    }

    private static Button userInfoButton(long userId) {
        return Button.secondary(USER_INFO_PREFIX + userId, "사용자 정보");
    }

    private static String quoteBlock(@Nullable String text, int limit) {
        if (text == null || text.isBlank()) {
            return "-# (내용 없음)";
        }
        return ">>> " + truncate(text, limit);
    }

    private static String numbered(List<String> revisions) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < revisions.size(); i++) {
            String content = revisions.get(i);
            sb.append(i + 1).append(". ").append(content == null || content.isBlank() ? "(내용 없음)" : content.replace("\n", " ")).append('\n');
        }
        return sb.toString().strip();
    }

    static String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }

    static String timestamp(Instant instant, char style) {
        return "<t:" + instant.getEpochSecond() + ":" + style + ">";
    }
}
