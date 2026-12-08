package me.mchdf.mcbot.users;

import net.dv8tion.jda.api.entities.User;

import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

import me.mchdf.mcbot.xp.XPCardColor;

public class UserData {

    private final String id;
    private String name;
    private int xp;
    private int level;
    private String xp_back_color;

    public UserData(User user) {
        this.id = user.getId();
        this.name = user.getName();
        this.xp = 1;
        this.level = 0;
    }

    public UserData(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getXP() {
        return xp;
    }

    public void setXP(int xp) {
        this.xp = xp;
    }

    public void removeXP(int xp) {
        this.xp -= xp;
    }

    public void addXP() throws NoSuchAlgorithmException {
        this.xp += SecureRandom.getInstanceStrong().nextInt(3, 5);
    }

    public void addXP(int xp) {
        this.xp += xp;
    }

    public int getLevel() {
        return level;
    }

    public void setLevel(int level) {
        this.level = level;
    }

    public void addLevel() {
        this.level += 1;
    }

    public void removeLevel() {
        this.level -= 1;
    }

    public String getXPColor() {
        return this.xp_back_color;
    }

    public void setXPColor(String color) {
        this.xp_back_color = color;
    }

    public void resetXPColor() {
        this.xp_back_color = XPCardColor.DEFAULT;
    }
}
