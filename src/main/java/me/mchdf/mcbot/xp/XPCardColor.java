package me.mchdf.mcbot.xp;

import java.util.HashMap;
import java.util.Map;

import me.mchdf.mcbot.users.UserData;

public class XPCardColor {
    
    public static final String DEFAULT = "#181818";
    public static final String RED = "#F73A3A";
    public static final String ORANGE = "#FFA03C";
    public static final String YELLOW = "";
    public static final String GREEN = "";
    public static final String AQUA = "";
    public static final String BLUE = "";
    public static final String PURPLE = "";
    public static final String MAGENTA = "";
    public static final String PINK = "";
    public static final String BROWN = "";
    public static final String BLACK = "";
    public static final String WHITE = "";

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
