package me.mchdf.mcbot.guild;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import me.mchdf.mcbot.Main;
import net.dv8tion.jda.api.entities.Guild;

public class GuildDataManager {

    private static GuildDataManager guildManager = null;

    private final HashMap<String, GuildData> guildMap;
    private final List<String> guildList;

    private GuildDataManager() {
        this.guildMap = new HashMap<>();
        this.guildList = new ArrayList<>();
    }

    public static GuildDataManager getData() {
        if (guildManager == null) {
            guildManager = new GuildDataManager();
        }
        return guildManager;
    }

    public void addGuild(String id, GuildData guildData) {
        this.guildMap.put(id, guildData);
        this.guildList.add(id);
    }

    public void addGuild(long id, GuildData guildData) {
        this.guildMap.put(String.valueOf(id), guildData);
        this.guildList.add(String.valueOf(id));
    }

    public void addGuild(Guild guild, GuildData guildData) {
        this.guildMap.put(guild.getId(), guildData);
        this.guildList.add(guild.getId());
    }

    public void removeGuild(Guild guild, GuildData guildData) {
        this.guildMap.remove(guild.getId());
        this.guildList.remove(guild.getId());
    }

    public GuildData fromGuild(String id) {
        return this.guildMap.get(id);
    }

    public GuildData fromGuild(long id) {
        return this.guildMap.get(String.valueOf(id));
    }

    public GuildData fromGuild(Guild guild) {
        return this.guildMap.get(guild.getId());
    }

    public void removeGuildData(String id) {
        this.guildMap.remove(id);
    }

    public void removeGuildData(long id) {
        this.guildMap.remove(String.valueOf(id));
    }

    public void removeGuildData(Guild guild) {
        this.guildMap.remove(guild.getId());
    }

    public boolean contains(String id) {
        return this.guildMap.containsKey(id);
    }

    public boolean contains(long id) {
        return this.guildMap.containsKey(String.valueOf(id));
    }

    public boolean contains(Guild guild) {
        return this.guildMap.containsKey(guild.getId());
    }

    public List<String> getGuildList() {
        return this.guildList;
    }

    public Guild getGuildList(String id) {
        Guild guild = null;
        try {
            guild = Main.bot.getGuildById(id);
        } catch (Exception ignored) {
        }
        return guild;
    }
}
