-- 007: XP 카드 테마 + 일별 XP 기록
--   1) users.xp_card_theme / xp_card_accent
--      유저가 고른 XP 카드 테마(코드의 CardTheme.key)와 강조 색 번호(테마마다 0~3).
--      기존 유저는 기본 테마(dark, 0)로 시작함.
--   2) xp_daily
--      "주간 활동" 테마의 최근 7일 그래프에 쓰는 날짜별 획득 XP.
--      날짜는 한국 시간 기준. 봇이 1분마다 모아서 더함 (잃은 XP는 기록하지 않음).
--   * 이 마이그레이션을 적용하기 전에도 봇은 동작함: 테마는 기본값으로 보이고
--     "저장"은 실패 안내가 뜨며, 주간 활동 테마는 "기록 없음"으로 나옴.
--   * users.xp_card_bg는 이제 쓰지 않음 (모든 행이 'DEFAULT'). 정리는 나중에 따로.
--
-- 실행: mysql mcbot < db/migration/007_xp_card_theme.sql

ALTER TABLE users
    ADD COLUMN xp_card_theme  VARCHAR(16) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL DEFAULT 'dark',
    ADD COLUMN xp_card_accent TINYINT UNSIGNED NOT NULL DEFAULT 0;

CREATE TABLE xp_daily (
    user_id VARCHAR(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
    day     DATE NOT NULL,
    xp      INT  NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id, day),
    KEY xp_daily_day (day)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
