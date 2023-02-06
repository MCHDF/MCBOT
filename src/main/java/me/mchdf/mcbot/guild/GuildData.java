package me.mchdf.mcbot.guild;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import me.mchdf.mcbot.Main;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel;

public class GuildData {

    private final String guildId;
    private Guild guild;
    private String logCh = null;
    private String messageDeleteLogChannel = null;
    private String messageUpdateLogChannel = null;
    private String filterExceptionCh = null;
    private String countCh = null;
    private String countChTitle = null;
    private int member_count;
    private boolean member_count_activate = false;

    private boolean collect_msg = false;

    private String ticketCa = null;
    private String ticketTh = null;

    private List<String> swearWords = null;
    private List<String> spamWords = null;

    public GuildData(Guild guild) {
        this.guildId = guild.getId();
    }

    public GuildData(long id) {
        this.guildId = String.valueOf(id);
    }

    public GuildData(String id) {
        this.guildId = id;
    }

    public void setGuild(String id) {
        this.guild = Main.bot.getGuildById(id);
    }

    public Guild getGuild(String id) {
        return this.guild;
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

    public void setLogChannel(long id) {
        this.logCh = String.valueOf(id);
    }

    public void setLogChannel(String id) {
        this.logCh = id;
    }

    public void setLogChannel(TextChannel channel) {
        this.logCh = channel.getId();
    }

    public TextChannel getLogChannel() {
        if (this.logCh != null) {
            return Main.bot.getTextChannelById(this.logCh);
        } else {
            return null;
        }
    }

    public String getLogChannelID() {
        if(this.logCh != null) {
            return this.logCh;
        } else {
            return null;
        }
    }

    public void removeLogChannel() {
        this.logCh = null;
    }

    public boolean hasLogChannel() {
        return this.logCh != null;
    }

    public void setCountChannel(String id) {
        this.countCh = id;
    }

    public void setCountChannel(long id) {
        this.countCh = String.valueOf(id);
    }

    public void setCountChannel(VoiceChannel channel) {
        this.countCh = channel.getId();
    }

    public VoiceChannel getCountChannel() {
        if (this.countCh != null) {
            return Main.bot.getVoiceChannelById(this.countCh);
        } else {
            return null;
        }
    }
    public String getCountChannelID() {
        if(this.countCh != null) {
            return this.countCh;
        } else {
            return null;
        }
    }


    public void removeCountChannel() {
        this.countCh = null;
    }

    public boolean hasCountChannel() {
        return this.countCh != null;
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
        if(this.messageDeleteLogChannel != null) {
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
        if(this.messageUpdateLogChannel != null) {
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
        this.countChTitle = title;
    }

    public String getCountChannelTitle() {
        if(this.countChTitle != null) {
            return this.countChTitle;
        } else {
            return null;
        }
    }

    public void removeCountChannelTitle() {
        this.countChTitle = null;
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
        if(this.filterExceptionCh != null) {
            return this.filterExceptionCh;
        } else {
            return null;
        }
    }

    public boolean hasFilterExceptionChannel() {
        return this.filterExceptionCh != null;
    }

    public void setSwearWords(List<String> list) {
        this.swearWords = list;
    }

    public void addSwearWords(String swear) {
        this.swearWords.add(swear);
    }

    public void removeSwearWords(String swear) {
        this.swearWords.remove(swear);
    }

    public List<String> getSwearList() {
        if (this.swearWords == null) {
            return null;
        }
        if (!this.swearWords.isEmpty()) {
            return this.swearWords;
        } else {
            return null;
        }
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
        return this.swearWords.isEmpty();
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
        this.spamWords = list;
    }

    public void addSpamWords(String word) {
        this.spamWords.add(word);
    }

    public void removeSpamWords() {
        // TOdo
    }

    public List<String> getSpamList() {
        if (this.spamWords == null) {
            return null;
        }
        if (!this.spamWords.isEmpty()) {
            return this.spamWords;
        } else {
            return null;
        }
    }

    public boolean hasSpamList() {
        return this.spamWords.isEmpty();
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
}
