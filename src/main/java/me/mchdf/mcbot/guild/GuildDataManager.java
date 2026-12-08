package me.mchdf.mcbot.guild;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import me.mchdf.mcbot.Main;
import net.dv8tion.jda.api.entities.Guild;

public class GuildDataManager {

    private static final GuildDataManager INSTANCE = new GuildDataManager();

    private final Map<String, GuildData> guildMap;

    private GuildDataManager() {
        this.guildMap = new LinkedHashMap<>();
    }

    public static GuildDataManager getData() {
        return INSTANCE;
    }

    public void addGuild(String id, GuildData guildData) {
        this.guildMap.put(id, guildData);
    }

    public void addGuild(long id, GuildData guildData) {
        addGuild(String.valueOf(id), guildData);
    }

    public void addGuild(Guild guild, GuildData guildData) {
        addGuild(guild.getId(), guildData);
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
        removeGuildData(String.valueOf(id));
    }

    public void removeGuildData(Guild guild) {
        removeGuildData(guild.getId());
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
        return new ArrayList<>(this.guildMap.keySet());
    }

    public Guild getGuild(String id) {
        return Main.bot.getGuildById(id);
    }
}
