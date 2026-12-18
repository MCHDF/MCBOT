package me.mchdf.mcbot.guild;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.log.LogConfig;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GuildData {

    private static final Logger LOGGER = LoggerFactory.getLogger(GuildData.class);
    public static final String DEFAULT_COUNT_CHANNEL_TITLE = "멤버 수 :";

    private final String guildId;
    private volatile LogConfig logConfig = LogConfig.defaults();
    private String filterExceptionCh = null;
    private String countChannel = null;
    private String countChannelTitle = null;
    private int member_count;
    private boolean member_count_activate = false;

    private boolean collect_msg = false;

    private String ticketCa = null;
    private String ticketTh = null;

    private List<String> swearWords = new ArrayList<>();
    private List<String> spamWords = new ArrayList<>();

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

    public VoiceChannel getCountChannel() {
        if (this.countChannel != null) {
            return Main.bot.getVoiceChannelById(this.countChannel);
        } else {
            return null;
        }
    }

    public String getCountChannelID() {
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

    public String getCountChannelTitle() {
        if (this.countChannelTitle != null) {
            return this.countChannelTitle;
        } else {
            return null;
        }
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

    /** 카운트 채널 이름을 현재 멤버 수로 갱신 (채널이 없으면 무시) */
    public void updateCountChannelName(int memberCount) {
        VoiceChannel channel = getCountChannel();
        if (channel == null) {
            return;
        }
        channel.getManager().setName(getCountChannelName(memberCount)).queue(null,
                error -> LOGGER.warn("카운트 채널 이름 변경 실패 (guild {}, channel {})", guildId, channel.getId(), error));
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

    public void setFilterExceptionChannel(String id) {
        this.filterExceptionCh = id;
    }

    public TextChannel getFilterExceptionChannel() {
        if (this.filterExceptionCh != null) {
            return Main.bot.getTextChannelById(this.filterExceptionCh);
        } else {
            return null;
        }
    }

    public String getFilterExceptionChannelID() {
        if (this.filterExceptionCh != null) {
            return this.filterExceptionCh;
        } else {
            return null;
        }
    }

    public boolean hasFilterExceptionChannel() {
        return this.filterExceptionCh != null;
    }

    public void setSwearWords(List<String> list) {
        this.swearWords = new ArrayList<>(Objects.requireNonNull(list, "list"));
    }

    public void addSwearWords(String swear) {
        this.swearWords.add(swear);
    }

    public void removeSwearWords(String swear) {
        this.swearWords.remove(swear);
    }

    public List<String> getSwearList() {
        return Collections.unmodifiableList(new ArrayList<>(this.swearWords));
    }

    public String getSwearWord(String message) {
        StringBuilder words = new StringBuilder();
        for (String swear : this.swearWords) {
            Pattern pattern = Pattern.compile(swear);
            Matcher matcher = pattern.matcher(message);

            while (matcher.find()) {
                words.append("\n").append(matcher.group());

                if (matcher.group() == null) {
                    break;
                }
            }
        }
        return words.toString();
    }

    public boolean hasSwearList() {
        return !this.swearWords.isEmpty();
    }

    public boolean containSwearWord(String message) {
        for (String swear : this.swearWords) {
            if (message.contains(swear)) {
                return true;
            }
        }
        return false;
    }

    public void setSpamWords(List<String> list) {
        this.spamWords = new ArrayList<>(Objects.requireNonNull(list, "list"));
    }

    public void addSpamWords(String word) {
        this.spamWords.add(word);
    }

    public void removeSpamWords() {
        // TOdo
    }

    public List<String> getSpamList() {
        return Collections.unmodifiableList(new ArrayList<>(this.spamWords));
    }

    public boolean hasSpamList() {
        return !this.spamWords.isEmpty();
    }

    public boolean containsSpamWords(String message) {
        for (String spam : spamWords) {
            if (message.contains(spam)) {
                return true;
            }
        }
        return false;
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
