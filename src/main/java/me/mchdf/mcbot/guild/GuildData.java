package me.mchdf.mcbot.guild;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import it.unimi.dsi.fastutil.objects.ObjectList;
import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.database.SQLDataSource;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.IMentionable;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel;

public class GuildData {

    private final String guildId;
    private String entryChannel = null;
    private String voiceEntryLogChannel = null;
    private String messageDeleteLogChannel = null;
    private String messageUpdateLogChannel = null;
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

    private ObjectList<IMentionable> tmpIMentionablesRoleList = null;
    private IMentionable tmpImentionableChannel = null;
    private String tmpRoleSet = null;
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

    public void setVoiceEntryLogChannel(String id) {
        this.voiceEntryLogChannel = id;
    }

    public void setVoiceEntryLogChannel(long id) {
        this.voiceEntryLogChannel = String.valueOf(id);
    }

    public void setVoiceEntryLogChannel(TextChannel channel) {
        this.voiceEntryLogChannel = channel.getId();
    }

    public String getVoiceEntryLogChannelID() {
        if (this.voiceEntryLogChannel != null) {
            return this.voiceEntryLogChannel;
        } else {
            return null;
        }
    }

    public TextChannel getVoiceEntryLogChannel() {
        if (this.voiceEntryLogChannel != null) {
            return Main.bot.getTextChannelById(this.voiceEntryLogChannel);
        } else {
            return null;
        }
    }

    public void removeVoiceEntryLogChannel() {
        this.voiceEntryLogChannel = null;
    }

    public boolean hasVoiceEntryLogChannel() {
        return voiceEntryLogChannel != null;
    }

    public void setEntryLogChannel(long id) {
        this.entryChannel = String.valueOf(id);
    }

    public void setEntryLogChannel(String id) {
        this.entryChannel = id;
    }

    public void setEntryLogChannel(TextChannel channel) {
        this.entryChannel = channel.getId();
    }

    public String getEntryLogChannelID() {
        if (this.entryChannel != null) {
            return this.entryChannel;
        } else {
            return null;
        }
    }

    public TextChannel getEntryLogChannel() {
        if (this.entryChannel != null) {
            return Main.bot.getTextChannelById(this.entryChannel);
        } else {
            return null;
        }
    }

    public void removeEntryLogChannel() {
        this.entryChannel = null;
    }

    public boolean hasEntryLogChannel() {
        return this.entryChannel != null;
    }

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

    public void setMessageDeleteLogChannel(String id) {
        this.messageDeleteLogChannel = id;
    }

    public void setMessageDeleteLogChannel(long id) {
        this.messageDeleteLogChannel = String.valueOf(id);
    }

    public void setMessageDeleteLogChannel(TextChannel channel) {
        this.messageDeleteLogChannel = channel.getId();
    }

    public TextChannel getMessageDeleteLogChannel() {
        if (this.messageDeleteLogChannel != null) {
            return Main.bot.getTextChannelById(this.messageDeleteLogChannel);
        } else {
            return null;
        }
    }

    public String getMessageDeleteLogChannelID() {
        if (this.messageDeleteLogChannel != null) {
            return this.messageDeleteLogChannel;
        } else {
            return null;
        }
    }

    public void removeMessageDeleteLogChannel() {
        this.messageDeleteLogChannel = null;
    }

    public boolean hasMessageDeleteLogChannel() {
        return this.messageDeleteLogChannel != null;
    }

    public void setMessageUpdateLogChannel(String id) {
        this.messageUpdateLogChannel = id;
    }

    public void setMessageUpdateLogChannel(long id) {
        this.messageUpdateLogChannel = String.valueOf(id);
    }

    public void setMessageUpdateLogChannel(TextChannel channel) {
        this.messageUpdateLogChannel = channel.getId();
    }

    public TextChannel getMessageUpdateLogChannel() {
        if (this.messageUpdateLogChannel != null) {
            return Main.bot.getTextChannelById(this.messageUpdateLogChannel);
        } else {
            return null;
        }
    }

    public String getMessageUpdateLogChannelID() {
        if (this.messageUpdateLogChannel != null) {
            return this.messageUpdateLogChannel;
        } else {
            return null;
        }
    }

    public void removeMessageUpdateLogChannel() {
        this.messageUpdateLogChannel = null;
    }

    public boolean hasMessageUpdateLogChannel() {
        return this.messageUpdateLogChannel != null;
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

    public void setTmpIMentionablesRoleList(ObjectList<IMentionable> list) {
        this.tmpIMentionablesRoleList = list;
    }

    public ObjectList<IMentionable> getTmpIMentionablesRoleList() {
        return this.tmpIMentionablesRoleList;
    }

    public boolean cleanTmpIMentionablesRoleList() {
        try {
            this.tmpIMentionablesRoleList = null;
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    public void setTmpRoleSet(String set) {
        this.tmpRoleSet = set;
    }

    public String getTmpRoleSet() {
        return this.tmpRoleSet;
    }

    public boolean cleanTmpRoleSet() {
        try {
            this.tmpRoleSet = null;
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    public IMentionable getTmpImentionableChannel() {
        return tmpImentionableChannel;
    }

    public void setTmpImentionableChannel(IMentionable imentionableChannel) {
        this.tmpImentionableChannel = imentionableChannel;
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
