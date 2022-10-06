package me.mchdf.mcbot.user;

import net.dv8tion.jda.api.entities.User;

import java.time.LocalDate;

public class UserData {

    private final String id;
    private String name = null;
    private int level = 0;
    private int xp = 0;
    private int money = 0;
    private String nextDaily = null;

    private boolean use_xp = false;
    private boolean use_economy = false;

    public UserData(User user) {
        this.id = user.getId();
        this.name = user.getName();
    }

    public UserData(String id) {
        this.id = id;
    }

    public String getID() {
        return this.id;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getName() {
        return this.name;
    }

    public void setLevel(int level) {
        this.level = level;
    }

    public void addLevel() {
        this.level++;
    }

    public int getLevel() {
        return this.level;
    }

    public void setXP(int xp) {
        this.xp = xp;
    }

    public void addXP(int xp) {
        this.xp += xp;
        if (this.xp >= level * 300) {
            this.xp -= level * 300;
            addLevel();
        }
    }

    public int getXP() {
        return this.xp;
    }

    public void setMoney(int money) {
        this.money = money;
    }

    public void addMoney(int money) {
        this.money += money;
    }

    public int getMoney() {
        return this.money;
    }

    public void setAllowXP() {
        this.use_xp = true;
    }

    public void setAllowEconomy() {
        this.use_economy = true;
    }

    public void setDenyXP() {
        this.use_xp = false;
    }

    public void setDenyEconomy() {
        this.use_economy = false;
    }

    public boolean isAllowedXP() {
        return this.use_xp;
    }

    public boolean isAllowedEconomy() {
        return this.use_economy;
    }

    public void setNextDaily(String date) {
        this.nextDaily = date;
    }

    public String getNextDaily() {
        return this.nextDaily;
    }

    public boolean isDailyDay() {
        return this.nextDaily.equals(String.valueOf(LocalDate.now().atStartOfDay()));
    }
}
