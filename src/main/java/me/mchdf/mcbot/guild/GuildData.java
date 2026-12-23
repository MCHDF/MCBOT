package me.mchdf.mcbot.guild;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.Objects;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.log.LogConfig;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel;
import net.dv8tion.jda.api.exceptions.InsufficientPermissionException;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GuildData {

    private static final Logger LOGGER = LoggerFactory.getLogger(GuildData.class);
    public static final String DEFAULT_COUNT_CHANNEL_TITLE = "멤버 수 :";
    /** 카운트 채널 제목의 최대 길이. guild_count_member.channel_title 컬럼(varchar(50))에 맞춤 */
    public static final int MAX_COUNT_CHANNEL_TITLE_LENGTH = 50;

    private final String guildId;
    private volatile LogConfig logConfig = LogConfig.defaults();
    private String countChannel = null;
    private String countChannelTitle = null;
    /** 카운트 채널을 껐을 때 쓰던 제목. 다시 켤 때 그대로 쓸 수 있게 기억해 둠 (guild_config.count_title) */
    private volatile String lastCountChannelTitle = null;
    private int member_count;
    private boolean member_count_activate = false;

    private boolean collect_msg = false;
    private volatile boolean infoOthersAllowed = true;

    private String ticketCa = null;
    private String ticketTh = null;

    private int fun_count;

    public GuildData(Guild guild) {
        this.guildId = guild.getId();
    }

    public GuildData(long id) {
        this.guildId = String.valueOf(id);
    }

    public GuildData(String id) {
        this.guildId = id;
    }

    public String getID() {
        return this.guildId;
    }

    public void setMemberCount(int count) {
        this.member_count = count;
    }

    public void setMemberCountActivate(boolean activate) {
        this.member_count_activate = activate;
    }

    public boolean isMemberCountActivate() {
        return this.member_count_activate;
    }

    public int getMemberCount() {
        return this.member_count;
    }

    public void addMemberCount() {
        this.member_count++;
    }

    public void removeMemberCount() {
        this.member_count--;
    }

    // ------------------------------------------------------------------ 로그 설정

    /** 현재 로그 설정 (저장은 LogConfigs가 즉시 처리하고, 성공한 뒤에 여기에 반영) */
    public LogConfig getLogConfig() {
        return this.logConfig;
    }

    public void setLogConfig(LogConfig config) {
        this.logConfig = Objects.requireNonNull(config, "config");
    }

    // ------------------------------------------------------------------ 카운트 채널

    public void setCountChannel(String id) {
        this.countChannel = id;
    }

    public void setCountChannel(long id) {
        this.countChannel = String.valueOf(id);
    }

    public void setCountChannel(VoiceChannel channel) {
        this.countChannel = channel.getId();
    }

    public @Nullable VoiceChannel getCountChannel() {
        if (this.countChannel != null) {
            return Main.bot.getVoiceChannelById(this.countChannel);
        } else {
            return null;
        }
    }

    public @Nullable String getCountChannelID() {
        if (this.countChannel != null) {
            return this.countChannel;
        } else {
            return null;
        }
    }


    public void removeCountChannel() {
        this.countChannel = null;
        this.countChannelTitle = null;
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement delete = connection.prepareStatement("DELETE FROM guild_count_member WHERE id = ?;")
        ) {
            delete.setString(1, guildId);
            delete.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public boolean hasCountChannel() {
        return this.countChannel != null;
    }

    public void setCountChannelTitle(String title) {
        this.countChannelTitle = title;
    }

    public @Nullable String getCountChannelTitle() {
        if (this.countChannelTitle != null) {
            return this.countChannelTitle;
        } else {
            return null;
        }
    }

    /** 카운트 채널을 끄기 전에 쓰던 제목. 없으면 null */
    public @Nullable String getLastCountChannelTitle() {
        return this.lastCountChannelTitle;
    }

    public void setLastCountChannelTitle(@Nullable String title) {
        this.lastCountChannelTitle = title == null || title.isBlank() ? null : title.strip();
    }

    /** 대시보드에 보여 줄 제목: 지금 제목, 없으면 끄기 전에 쓰던 제목, 그것도 없으면 기본 제목 */
    public String getCountChannelTitleOrLast() {
        if (this.countChannelTitle != null && !this.countChannelTitle.isBlank()) {
            return this.countChannelTitle.strip();
        }
        return this.lastCountChannelTitle != null ? this.lastCountChannelTitle : DEFAULT_COUNT_CHANNEL_TITLE;
    }

    public void removeCountChannelTitle() {
        this.countChannelTitle = null;
    }

    /** 카운트 채널 이름 = 제목 + 공백 + 멤버 수 (제목이 없으면 기본 제목) */
    public String getCountChannelName(int memberCount) {
        String title = this.countChannelTitle != null && !this.countChannelTitle.isBlank()
                ? this.countChannelTitle.strip()
                : DEFAULT_COUNT_CHANNEL_TITLE;
        return title + " " + memberCount;
    }

    /** 카운트 채널 이름을 현재 멤버 수로 갱신 (채널이 없으면 무시). 시작할 때도 모든 길드에서 부르므로 실패해도 예외를 던지지 않는다. */
    public void updateCountChannelName(int memberCount) {
        VoiceChannel channel = getCountChannel();
        if (channel == null) {
            return;
        }
        rename(channel, getCountChannelName(memberCount));
    }

    void rename(VoiceChannel channel, String name) {
        try {
            channel.getManager().setName(name).queue(null,
                    error -> LOGGER.warn("카운트 채널 이름 변경 실패 (guild {}, channel {})", guildId, channel.getId(), error));
        } catch (InsufficientPermissionException e) {
            // JDA는 봇에게 권한이 없으면 요청을 보내기 전에 바로 던진다.
            LOGGER.warn("봇 권한이 모자라 카운트 채널 이름을 바꾸지 못함 (guild {}, channel {}, permission {})",
                    guildId, channel.getId(), e.getPermission());
        }
    }

    public void setAllowCollectMessage() {
        this.collect_msg = true;
    }

    public void setDenyCollectMessage() {
        this.collect_msg = false;
    }

    public boolean isAllowedCollectMessage() {
        return this.collect_msg;
    }

    // ------------------------------------------------------------------ /info 설정

    /** /info로 다른 멤버의 정보를 볼 수 있는지 (저장은 MCGuild가 즉시 처리하고, 성공한 뒤에 여기에 반영) */
    public boolean isInfoOthersAllowed() {
        return this.infoOthersAllowed;
    }

    public void setInfoOthersAllowed(boolean allowed) {
        this.infoOthersAllowed = allowed;
    }

    //

    public void setTicketCategorylID(String id) {
        this.ticketCa = id;
    }

    public String getTicketCategorylID() {
        return this.ticketCa;
    }

    public void removeTicketCategorylID() {
        this.ticketCa = null;
    }

    public boolean hasTicketCatagory() {
        return this.ticketCa != null ? true : false;
    }

    public void setTicketThreadID(String id) {
        this.ticketTh = id;
    }

    public String getTicketThreadID() {
        return this.ticketTh;
    }

    public void removeTicketThreadID() {
        this.ticketTh = null;
    }

    public boolean hasTicketThread() {
        return this.ticketTh != null ? true : false;
    }

    public int getFun_count() {
        return fun_count;
    }

    public void setFun_count(int fun_count) {
        this.fun_count = fun_count;
    }

    public void addFun_Count() {
        this.fun_count += 1;
    }
}
