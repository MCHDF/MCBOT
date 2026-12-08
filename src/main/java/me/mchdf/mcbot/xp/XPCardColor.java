package me.mchdf.mcbot.xp;

import java.util.HashMap;
import java.util.Map;

import me.mchdf.mcbot.users.UserData;

public class XPCardColor {
    
    public static final String DEFAULT = "#181818";
    public static final String RED = "#F73A3A";
    public static final String ORANGE = "#FFA03C";
    public static final String YELLOW = "#FFFF00";
    public static final String GREEN = "#00FF00";
    public static final String AQUA = "#00FFFF";
    public static final String BLUE = "#0000FF";
    public static final String PURPLE = "#800080";
    public static final String MAGENTA = "#FF00FF";
    public static final String PINK = "#FF69B4";
    public static final String BROWN = "#A52A2A";
    public static final String BLACK = "#000000";
    public static final String WHITE = "#FFFFFF";

    public static String convertToHexColor(String color) {
        Map<String, String> hexColor = new HashMap<>();
        hexColor.put("RED", RED);
        hexColor.put("ORANGE", ORANGE);
        hexColor.put("YELLOW", YELLOW);
        hexColor.put("GREEN", GREEN);
        hexColor.put("AQUA", AQUA);
        hexColor.put("BLUE", BLUE);
        hexColor.put("PURPLE", PURPLE);
        hexColor.put("MAGENTA", MAGENTA);
        hexColor.put("PINK", PINK);
        hexColor.put("BROWN", BROWN);
        hexColor.put("BLACK", BLACK);
        hexColor.put("WHITE", WHITE);
        return hexColor.getOrDefault(color, DEFAULT);
    }

    public static void setUserXPColor(UserData data, String color) {
        data.setXPColor(convertToHexColor(color));
    }
    
}
