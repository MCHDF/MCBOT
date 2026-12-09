package me.mchdf.mcbot.message;

import java.awt.Color;
import java.io.File;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import me.mchdf.mcbot.database.query.Attachments;
import me.mchdf.mcbot.database.query.Messages;
import me.mchdf.mcbot.database.query.MCUser;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.*;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.events.message.MessageDeleteEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.utils.FileUpload;

import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MessageDelete extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(MessageDelete.class);


    @Override
    public void onMessageDelete(@NotNull MessageDeleteEvent event) {
        try {
            if (!event.isFromGuild()) {
                return;
            }

            LOGGER.debug("메시지 삭제(" + event.getMessageId() + ")");

            // 로그 채널 설정과 관계없이 삭제 시각은 항상 기록 (행은 지우지 않음)
            Optional<Messages.StoredMessage> stored = Messages.find(event.getMessageIdLong());
            stored.ifPresent(m -> Messages.markDeleted(m.id(), Instant.now()));

            GuildData data = GuildDataManager.getData().fromGuild(event.getGuild());
            if (!data.hasMessageDeleteLogChannel()) {
                LOGGER.debug("메시지 삭제 로그 채널 없음 (" + event.getGuild().getId() + ")");
                return;
            }

            String messageId = event.getMessageId();
            User user = MCUser.getUserFromMessageId(messageId) == null ? MCUser.getUserFromAttachment(messageId) : MCUser.getUserFromMessageId(messageId);
            if (user == null || user.isBot() || user.isSystem()) {
                LOGGER.debug("유저 인식 불가 혹은 일반 유저가 아님 (봇, 시스템)");
                return;
            }

            String message = stored.map(Messages.StoredMessage::content).orElse(null);
            List<String> attachName;
            try {
                attachName = Attachments.getAttachments(messageId);
            } catch (SQLException e) {
                LOGGER.error("첨부파일 정보를 조회하지 못했습니다. 메시지 삭제 로그 처리를 중단합니다. ({})", messageId, e);
                return;
            }

            if (message == null || message.isBlank()) {
                message = "None";
                if (attachName.isEmpty()) {
                    LOGGER.debug("메시지, 파일 모두 존재하지 않음 (" + messageId + ")");
                    return;
                }
            }

            TextChannel logCh = data.getMessageDeleteLogChannel();
            MessageEmbed embed = new EmbedBuilder()
                    .addField("삭제됨", truncate(message, MessageEmbed.VALUE_MAX_LENGTH), false)
                    .addField("[ 채널 ]", event.getChannel().getAsMention(), true)
                    .addField("[ 태그 ]", user.getAsMention(), true)
                    .setColor(Color.RED)
                    .setAuthor(user.getName(), user.getAvatarUrl(), user.getAvatarUrl())
                    .setTimestamp(Instant.now())
                    .build();
            Message log = logCh.sendMessageEmbeds(embed).complete();
            LOGGER.debug("로그 업로드 완료 (" + log.getId() + ")");

            if (!attachName.isEmpty()) {
                String guild_dir = "/home/mchdf/discord/" + event.getGuild().getId();
                String channel_dir = guild_dir + "/" + event.getChannel().getId();
                String msg_dir = channel_dir + "/" + event.getMessageId();

                File guild_folder = new File(guild_dir);
                File channel_folder = new File(channel_dir);
                File msg_folder = new File(msg_dir);
                Attachments.deleteAttachmentsCache(messageId);

                attachName.forEach(attach -> {
                    try {
                        String dir = msg_dir + "/" + attach;
                        File file = new File(dir);
                        if (!file.exists()) {
                            return;
                        }
                        switch (event.getGuild().getBoostTier()) {
                            case TIER_2 -> {
                                // 50MB
                                if (file.length() > event.getGuild().getMaxFileSize()) {
                                    LOGGER.info("서버에 업로드 가능한 용량보다 큽니다. (>50MB) TIER_2");
                                } else {
                                    logCh.sendFiles(FileUpload.fromData(file)).queue();
                                }
                            }
                            case TIER_3 -> {
                                // 100MB
                                if (file.length() > event.getGuild().getMaxFileSize()) {
                                    LOGGER.info("서버에 업로드 가능한 용량보다 큽니다. (>100MB) TIER_3");
                                } else {
                                    logCh.sendFiles(FileUpload.fromData(file)).queue();
                                }
                            }
                            default -> {
                                // 8MB
                                if (file.length() > event.getGuild().getMaxFileSize()) {
                                    LOGGER.info("서버에 업로드 가능한 용량보다 큽니다. (>8MB) TIER_X");
                                } else {
                                    logCh.sendFiles(FileUpload.fromData(file)).queue();
                                }
                            }
                        }

                        if (file.delete()) {
                            LOGGER.debug("\"" + dir + "\" 파일 삭제 완료");
                        }
                    } catch (Exception ignored) {

                    }
                });
                if (msg_folder.delete()) {
                    LOGGER.info("메시지 폴더 삭제 완료 (" + event.getMessageId() + ")");
                }

                if (channel_folder.listFiles().length == 0 && channel_folder.isDirectory()) {
                    LOGGER.info("채널 폴더가 비어있음을 확인.");
                    if (channel_folder.delete()) {
                        LOGGER.info("채널 폴더 삭제 완료");
                    }
                }

                if (guild_folder.listFiles().length == 0 && guild_folder.isAbsolute()) {
                    LOGGER.info("길드 폴더가 비어있음을 확인.");
                    if (guild_folder.delete()) {
                        LOGGER.info("길드 폴더 삭제 완료");
                    }
                }
            }
            LOGGER.info(event.getMessageId());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }
}
