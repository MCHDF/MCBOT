package me.mchdf.mcbot.database;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.database.query.DsUser;
import me.mchdf.mcbot.database.query.MCGuild;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.utils.Config;

public class PiSQL {

    private static final Logger LOGGER = LoggerFactory.getLogger(PiSQL.class);
    static String host = Config.DB_HOST;
    static String user = Config.DB_USER;
    static String pass = Config.DB_PASS;
    static String schema = Config.DB_SCHEMA;

    public static void connect() {
        if (host == null || schema == null || user == null || pass == null) {
            LOGGER.warn("데이터베이스 접속에 필요한 정보가 누락되었습니다. .env 파일을 다시 한번 확인하여 주세요.");
            Main.bot.shutdownNow();
            System.exit(0);
        } else {
            long start = System.currentTimeMillis();
            LOGGER.info("Connect Database...");
            String jdbc = "jdbc:mariadb://" + host + "/" + schema + "?allowPublicKeyRetrieval=true&useSSL=false";
            SQLDataSource.setConfig(new HikariConfigBuilder()
                    .setJdbcUrl(jdbc)
                    .setUsername(user)
                    .setPassword(pass)
            );
            long end = System.currentTimeMillis();
            LOGGER.info("Done! ({}ms)", (end - start));
        }
    }

    public static void loadData() {
        MCGuild.initialize();
        DsUser.initialize();
    }
}
