package me.mchdf.mcbot.utils;

import com.google.gson.Gson;

import io.github.cdimascio.dotenv.Dotenv;

public class Config {
    static Dotenv dotenv = Dotenv.load();
    public static final Gson PUBLIC_GSON = new Gson();

    public static final String CLIENT_TOKEN = dotenv.get("CLIENT_TOKEN");
    public static final String TEST_CLIENT_TOKEN = dotenv.get("TEST_CLIENT_TOKEN");

    public static final String ZBC_GUILD_ID = dotenv.get("ZBC_GUILD_ID");
    public static final String TEST_GUID_ID = dotenv.get("TEST_GUILD_ID");

    public static final String TICKET_CATEGORY_ID = dotenv.get("TICKET_CATEGORY_ID");

    public static final String DB_HOST = dotenv.get("DATABASE_HOST");
    public static final String DB_USER = dotenv.get("DATABASE_USER");
    public static final String DB_PASS = dotenv.get("DATABASE_PASS");
    public static final String DB_SCHEMA = dotenv.get("DATABASE_SCHEMA");

    public static final String OWNER_ID = dotenv.get("OWNER");

    public static final String FILTER_PATH = dotenv.get("FILTER_PATH");
}
