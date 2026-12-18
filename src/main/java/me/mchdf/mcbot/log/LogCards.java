package me.mchdf.mcbot.log;

import java.awt.Color;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import me.mchdf.mcbot.database.query.Messages;
import me.mchdf.mcbot.database.query.Messages.Revision;
import me.mchdf.mcbot.database.query.Messages.StoredMessage;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.components.container.Container;
import net.dv8tion.jda.api.components.container.ContainerChildComponent;
import net.dv8tion.jda.api.components.filedisplay.FileDisplay;
import net.dv8tion.jda.api.components.mediagallery.MediaGallery;
import net.dv8tion.jda.api.components.mediagallery.MediaGalleryItem;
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

    private static final String HISTORY_PREFIX = "logcard:history:";
    /** 수정 로그에서 이보다 긴 본문은 앞부분만 보여 주고 전체는 txt로 붙임 */
    private static final int LONG_TEXT = 500;
    private static final int LONG_LINES = 8;
    private static final int PREVIEW_TEXT = 200;
    private static final int PREVIEW_LINES = 3;
    /** 수정 기록 카드에서 판마다 보여 줄 최대 글자 수와 최대 판 수 */
    private static final int HISTORY_ENTRY_TEXT = 300;
    private static final int HISTORY_ENTRIES = 8;

    /** 카드를 보냅니다. 멘션 알림은 보내지 않습니다. */
    public static MessageCreateAction send(TextChannel logChannel, Container card) {
        return logChannel.sendMessageComponents(card).useComponentsV2().setAllowedMentions(List.of());
    }

    // ------------------------------------------------------------------ message

    /**
     * 카드 안에 다시 올릴 첨부.
     *
     * @param upload  올릴 파일 (이름은 {@link #uploadName}으로 정리된 것)
     * @param media   이미지·영상이면 갤러리로, 아니면 파일로 붙임
     * @param spoiler 원본이 스포일러였으면 로그에서도 가림
     */
    public record CardFile(FileUpload upload, boolean media, boolean spoiler) {
    }

    /** 보관하지 못한 첨부. 이름과 크기, 이유만 남김 */
    public record SkippedFile(String name, @Nullable Long sizeBytes, String reason) {
    }

    /**
     * 메시지 삭제
     *
     * @param author   작성자 (조회 실패 시 null)
     * @param deleter  감사 로그에서 찾은 삭제한 사람 (본인 삭제 · 찾지 못함이면 null)
     * @param total    원본 메시지의 첨부 수 (스티커 포함)
     * @param files    카드 안에 붙일 첨부 (최대 10개)
     * @param followUp 카드에 다 담지 못해 아래에 이어서 올릴 첨부 수
     * @param skipped  보관하지 못한 첨부
     */
    public static Container messageDeleted(GuildChannel channel, long authorId, @Nullable User author, @Nullable User deleter,
                                           @Nullable String content, List<String> revisions, OffsetDateTime createdAt,
                                           int total, List<CardFile> files, int followUp, List<SkippedFile> skipped) {
        String title = "메시지 삭제됨";
        if (total > 0) {
            title += skipped.isEmpty()
                    ? " · 첨부 " + total + "개"
                    : " · 첨부 " + total + "개 중 " + (total - skipped.size()) + "개 보관";
        }

        List<ContainerChildComponent> children = new ArrayList<>();
        children.add(header(author, title,
                "작성자 <@" + authorId + "> · 채널 " + channel.getAsMention()));
        children.add(Separator.createDivider(Separator.Spacing.SMALL));
        children.add(TextDisplay.of(quoteBlock(content, CONTENT_LIMIT)));
        if (!revisions.isEmpty()) {
            children.add(TextDisplay.of("**수정 전 내용**\n" + truncate(numbered(revisions), HISTORY_LIMIT)));
        }

        boolean hasMedia = addFiles(children, files);
        if (followUp > 0) {
            children.add(TextDisplay.of("-# 📎 나머지 첨부 " + followUp + "개는 아래에 이어서 올려요"));
        }

        if (!skipped.isEmpty()) {
            children.add(skippedBlock(skipped));
        }

        List<String> notes = new ArrayList<>();
        if (hasMedia && files.stream().anyMatch(file -> !file.media())) {
            notes.add("-# 이미지는 갤러리로, 나머지는 파일로 다시 올렸어요");
        }
        if (files.stream().anyMatch(CardFile::spoiler)) {
            notes.add("-# 원본에서 스포일러였던 첨부는 로그에서도 가려서 올려요");
        }
        notes.add("-# "
                + (deleter != null ? "삭제한 사람 " + deleter.getAsMention() + " · " : "")
                + "작성 " + timestamp(createdAt.toInstant(), 'f') + " · 삭제 " + timestamp(Instant.now(), 't'));
        children.add(TextDisplay.of(String.join("\n", notes)));
        children.add(ActionRow.of(
                userInfoButton(authorId),
                Button.link(channel.getJumpUrl(), "채널로 이동")));
        return Container.of(children).withAccentColor(DELETE);
    }

    /**
     * 이미지·영상은 갤러리 하나로, 나머지는 파일 블록으로 붙입니다.
     *
     * @return 갤러리를 붙였는지
     */
    private static boolean addFiles(List<ContainerChildComponent> children, List<CardFile> files) {
        List<MediaGalleryItem> gallery = files.stream()
                .filter(CardFile::media)
                .map(file -> MediaGalleryItem.fromFile(file.upload()).withSpoiler(file.spoiler()))
                .toList();
        if (!gallery.isEmpty()) {
            children.add(MediaGallery.of(gallery));
        }
        files.stream()
                .filter(file -> !file.media())
                .map(file -> FileDisplay.fromFile(file.upload()).withSpoiler(file.spoiler()))
                .forEach(children::add);
        return !gallery.isEmpty();
    }

    private static TextDisplay skippedBlock(List<SkippedFile> skipped) {
        String lines = skipped.stream()
                .map(file -> "-# " + file.name() + (file.sizeBytes() != null ? " · " + formatSize(file.sizeBytes()) : "")
                        + " · " + file.reason())
                .collect(Collectors.joining("\n"));
        return TextDisplay.of("⚠️ **" + skipped.size() + "개 파일은 보관하지 못했어요**\n" + truncate(lines, 600));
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

    /**
     * 메시지 수정 내용.
     *
     * @param contentChanged  본문이 바뀌었는지 (첨부만 빠진 수정이면 false)
     * @param before          수정 전 본문 (본문이 그대로면 현재 본문)
     * @param after           수정 후 본문
     * @param revision        본문 수정 횟수 (이번 수정 포함)
     * @param transcript      본문이 길 때 전체 비교 txt ({@link #editTranscript}), 짧으면 null
     * @param removedCount    이번 수정으로 빠진 첨부 수
     * @param removedFiles    카드 안에 붙일 빠진 첨부
     * @param removedFollowUp 카드에 다 담지 못해 아래에 이어서 올릴 빠진 첨부 수
     * @param removedSkipped  빠진 첨부 중 보관하지 못한 것
     * @param removedLabels   빠진 첨부의 "이름 크기" 목록 (하단에 표시)
     */
    public record MessageEdit(boolean contentChanged, @Nullable String before, @Nullable String after, int revision,
                              @Nullable FileUpload transcript, int removedCount, List<CardFile> removedFiles,
                              int removedFollowUp, List<SkippedFile> removedSkipped, List<String> removedLabels) {
    }

    public static Container messageUpdated(GuildChannel channel, User author, long messageId, MessageEdit edit,
                                           OffsetDateTime createdAt, OffsetDateTime editedAt, String jumpUrl) {
        boolean removed = edit.removedCount() > 0;
        String title = "메시지 수정됨";
        if (removed) title += edit.contentChanged() ? " · 본문과 첨부 변경" : " · 첨부 변경";

        List<ContainerChildComponent> children = new ArrayList<>();
        children.add(header(author, title, "작성자 " + author.getAsMention() + " · 채널 " + channel.getAsMention()));
        children.add(Separator.createDivider(Separator.Spacing.SMALL));

        boolean isLong = edit.transcript() != null;
        if (edit.contentChanged()) {
            children.add(TextDisplay.of("**수정 전**\n" + quoteBlock(preview(edit.before(), isLong), CONTENT_LIMIT)));
            children.add(TextDisplay.of("**수정 후**\n" + quoteBlock(preview(edit.after(), isLong), CONTENT_LIMIT)));
            if (isLong) {
                children.add(TextDisplay.of("-# 앞부분만 표시 · " + length(edit.before()) + "자 → " + length(edit.after())
                        + "자 · 전체 비교는 아래 파일에 있어요"));
                children.add(FileDisplay.fromFile(edit.transcript()));
            }
        } else {
            children.add(TextDisplay.of("**본문** · 바뀌지 않음\n" + quoteBlock(preview(edit.after(), true), CONTENT_LIMIT)));
        }

        if (removed) {
            children.add(Separator.createDivider(Separator.Spacing.SMALL));
            children.add(TextDisplay.of("**첨부 " + edit.removedCount() + "개 제거됨**"));
            addFiles(children, edit.removedFiles());
            if (edit.removedFollowUp() > 0) {
                children.add(TextDisplay.of("-# 📎 나머지 " + edit.removedFollowUp() + "개는 아래에 이어서 올려요"));
            }
            if (!edit.removedSkipped().isEmpty()) {
                children.add(skippedBlock(edit.removedSkipped()));
            }
        }

        List<String> footer = new ArrayList<>();
        if (removed) {
            footer.add(truncate(String.join(", ", edit.removedLabels()), 300));
        }
        footer.add("작성 " + timestamp(createdAt.toInstant(), 'f'));
        footer.add("수정 " + timestamp(editedAt.toInstant(), 't'));
        if (edit.contentChanged()) {
            footer.add(edit.revision() + "번째 수정");
        }
        String notes = "-# " + String.join(" · ", footer);
        if (edit.removedFiles().stream().anyMatch(CardFile::spoiler)) {
            notes += "\n-# 원본에서 스포일러였던 첨부는 로그에서도 가려서 올려요";
        }
        children.add(TextDisplay.of(notes));

        List<Button> buttons = new ArrayList<>();
        buttons.add(userInfoButton(author.getIdLong()));
        if (edit.revision() > 0) {
            buttons.add(Button.secondary(HISTORY_PREFIX + messageId, "수정 기록"));
        }
        buttons.add(Button.link(jumpUrl, "메시지로 이동"));
        children.add(ActionRow.of(buttons));
        return Container.of(children).withAccentColor(UPDATE);
    }

    /**
     * 본문이 길면 수정 전후 전체 내용을 담은 txt를 만듭니다.
     *
     * @return 짧으면(카드에 다 보이면) null
     */
    public static @Nullable FileUpload editTranscript(long messageId, @Nullable String before, @Nullable String after) {
        if (!isLong(before) && !isLong(after)) return null;
        String text = "메시지 수정 내역 #" + messageId + "\n\n"
                + "[수정 전] " + length(before) + "자\n" + (before == null ? "(내용 없음)" : before) + "\n\n"
                + "[수정 후] " + length(after) + "자\n" + (after == null ? "(내용 없음)" : after) + "\n";
        String id = String.valueOf(messageId);
        return FileUpload.fromData(text.getBytes(StandardCharsets.UTF_8),
                "수정내역_" + id.substring(Math.max(0, id.length() - 4)) + ".txt");
    }

    private static boolean isLong(@Nullable String text) {
        return text != null && (text.length() > LONG_TEXT || text.lines().count() > LONG_LINES);
    }

    /** 긴 본문은 앞부분만 (줄 수와 글자 수 모두 제한) */
    private static @Nullable String preview(@Nullable String text, boolean shorten) {
        if (text == null || !shorten || !isLong(text)) return text;
        String head = text.lines().limit(PREVIEW_LINES).collect(Collectors.joining("\n"));
        if (head.length() > PREVIEW_TEXT) head = head.substring(0, PREVIEW_TEXT);
        return head.strip() + "…";
    }

    private static String length(@Nullable String text) {
        return String.format("%,d", text == null ? 0 : text.length());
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
        if (event.getComponentId().startsWith(HISTORY_PREFIX)) {
            onHistoryButton(event);
            return;
        }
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

    // ------------------------------------------------------------------ "수정 기록" 버튼

    private static void onHistoryButton(ButtonInteractionEvent event) {
        long messageId;
        try {
            messageId = Long.parseLong(event.getComponentId().substring(HISTORY_PREFIX.length()));
        } catch (NumberFormatException e) {
            return;
        }
        if (messageId == LogTestCards.TEST_MESSAGE_ID) {
            event.reply("테스트 로그라 수정 기록이 없어요. 실제 수정 로그에서는 원본부터 모든 수정 내용을 보여 줘요.").setEphemeral(true).queue();
            return;
        }
        event.deferReply(true).queue();
        Optional<StoredMessage> message = Messages.find(messageId);
        List<Revision> revisions = Messages.findRevisions(messageId);
        if (message.isEmpty() || revisions.isEmpty()) {
            event.getHook().sendMessage("이 메시지의 수정 기록이 없어요.").queue();
            return;
        }
        event.getHook().sendMessageComponents(editHistory(message.get(), revisions))
                .useComponentsV2().setAllowedMentions(List.of()).queue();
    }

    /**
     * 원본부터 지금까지의 모든 판. 최근 {@value #HISTORY_ENTRIES}판만 카드에 보이고,
     * 넘치거나 잘린 판이 있으면 전체를 txt로 붙입니다.
     */
    static Container editHistory(StoredMessage message, List<Revision> revisions) {
        record Version(String label, @Nullable String content, @Nullable Instant until) {
        }
        List<Version> versions = new ArrayList<>();
        for (Revision revision : revisions) {
            String label = revision.revision() == 1 ? "원본" : (revision.revision() - 1) + "번째 수정";
            versions.add(new Version(label, revision.content(), revision.replacedAt()));
        }
        versions.add(new Version((message.isDeleted() ? "삭제 전 마지막 내용" : "현재")
                + " (" + revisions.size() + "번째 수정)", message.content(), null));

        StringBuilder body = new StringBuilder();
        StringBuilder full = new StringBuilder("메시지 수정 기록 #" + message.id() + "\n\n");
        boolean cut = versions.size() > HISTORY_ENTRIES;
        for (int i = 0; i < versions.size(); i++) {
            Version version = versions.get(i);
            String content = version.content() == null || version.content().isBlank() ? null : version.content();
            full.append('[').append(version.label()).append("]\n").append(content == null ? "(내용 없음)" : content).append("\n\n");
            if (i < versions.size() - HISTORY_ENTRIES) continue;

            body.append("**").append(version.label()).append("**");
            if (version.until() != null) body.append(" · ").append(timestamp(version.until(), 'f')).append("까지");
            body.append('\n');
            if (content == null) {
                body.append("-# (내용 없음)");
            } else {
                if (content.length() > HISTORY_ENTRY_TEXT) cut = true;
                body.append(truncate(content, HISTORY_ENTRY_TEXT).lines().map(line -> "> " + line)
                        .collect(Collectors.joining("\n")));
            }
            body.append("\n\n");
        }

        List<ContainerChildComponent> children = new ArrayList<>();
        children.add(TextDisplay.of("### 수정 기록 · " + revisions.size() + "번 수정\n"
                + "작성자 <@" + message.authorId() + "> · 채널 <#" + message.channelId() + "> · 작성 "
                + timestamp(message.createdAt(), 'f')));
        children.add(Separator.createDivider(Separator.Spacing.SMALL));
        if (versions.size() > HISTORY_ENTRIES) {
            children.add(TextDisplay.of("-# 이전 " + (versions.size() - HISTORY_ENTRIES) + "판은 아래 파일에 있어요"));
        }
        children.add(TextDisplay.of(truncate(body.toString().strip(), 3300)));
        if (cut) {
            children.add(FileDisplay.fromFile(FileUpload.fromData(full.toString().getBytes(StandardCharsets.UTF_8),
                    "수정기록_" + message.id() + ".txt")));
        }
        return Container.of(children).withAccentColor(UPDATE);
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

    /** 2.4 MB, 12 KB 처럼 사람이 읽기 쉬운 크기 */
    public static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return Math.round(bytes / 1024.0) + " KB";
        double mb = bytes / (1024.0 * 1024.0);
        return (mb < 100 ? String.format("%.1f", mb) : String.valueOf(Math.round(mb))) + " MB";
    }

    /**
     * 카드에서 {@code attachment://이름}으로 가리킬 파일 이름.
     * Discord가 업로드할 때 바꾸는 공백·특수 문자를 미리 '_'로 바꿔서 참조가 어긋나지 않게 하고,
     * 같은 이름이 있으면 앞에 번호를 붙입니다.
     *
     * @param used 이미 쓴 이름 (이 메서드가 새 이름을 추가함)
     */
    public static String uploadName(String fileName, Set<String> used) {
        String name = fileName.replaceAll("[^\\p{L}\\p{N}._-]", "_");
        if (name.isEmpty() || name.chars().allMatch(c -> c == '.' || c == '_')) name = "file" + name;
        String candidate = name;
        for (int i = 2; !used.add(candidate.toLowerCase()); i++) {
            candidate = i + "_" + name;
        }
        return candidate;
    }

    static String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }

    static String timestamp(Instant instant, char style) {
        return "<t:" + instant.getEpochSecond() + ":" + style + ">";
    }
}
