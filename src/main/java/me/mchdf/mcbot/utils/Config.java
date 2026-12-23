package me.mchdf.mcbot.utils;

import io.github.cdimascio.dotenv.Dotenv;

public class Config {
    static Dotenv dotenv = Dotenv.load();

    public static final String CLIENT_TOKEN = dotenv.get("CLIENT_TOKEN");

    public static final String ZBC_GUILD_ID = dotenv.get("ZBC_GUILD_ID");
    public static final String TEST_GUILD_ID = dotenv.get("TEST_GUILD_ID");

    /** 스킨 지원 티켓을 받을 서버 ID, 쉼표로 구분 (선택, 없으면 ZBC 서버만) */
    public static final String TICKET_SERVE_GUILD_IDS = dotenv.get("TICKET_SERVE_GUILD_IDS");

    public static final String DB_HOST = dotenv.get("DATABASE_HOST");
    public static final String DB_USER = dotenv.get("DATABASE_USER");
    public static final String DB_PASS = dotenv.get("DATABASE_PASS");
    public static final String DB_SCHEMA = dotenv.get("DATABASE_SCHEMA");

    public static final String OWNER_ID = dotenv.get("OWNER");

    /** 지원 서버 초대 링크 (선택, 없으면 /about 에서 버튼 숨김) */
    public static final String SUPPORT_URL = dotenv.get("SUPPORT_URL");

    /** 첨부파일 저장 루트 (선택, 없으면 파일을 내려받지 않고 기록만 남김) */
    public static final String ATTACHMENT_DIR = dotenv.get("ATTACHMENT_DIR");

    /** 관리 홈페이지용 내부 API (선택, 포트와 토큰이 모두 있어야 켜짐). 홈페이지는 별도 저장소: https://github.com/MCHDF/mcbot-web */
    public static final String DASHBOARD_API_HOST = dotenv.get("DASHBOARD_API_HOST", "127.0.0.1");
    public static final String DASHBOARD_API_PORT = dotenv.get("DASHBOARD_API_PORT");
    public static final String DASHBOARD_API_TOKEN = dotenv.get("DASHBOARD_API_TOKEN");

}
