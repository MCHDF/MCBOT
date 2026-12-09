-- 003: 로그 설정 구조 개편
--   guild_config (logCh_id, msg_delete, msg_update, voiceLogCh_id)
--     -> guild_log_settings          길드별 기본 로그 채널
--        guild_log_categories        카테고리(message, member, voice)별 켜짐 · 채널 · 기록할 이벤트 · 봇 무시
--        guild_log_excluded_channels 카테고리별 제외 채널
--   * channel_id가 NULL인 카테고리는 기본 로그 채널을 사용
--   * events: 쉼표로 구분한 이벤트 키 (코드의 LogEvent.key). 알 수 없는 키는 무시
--   * 설정은 /log setup 패널에서 '저장'을 누를 때 한 번에 기록 (30초 주기 저장에 의존하지 않음)
--   * guild_config의 기존 컬럼은 건드리지 않고 남겨 둠 (더 이상 읽거나 쓰지 않음, 검증 후 별도 단계에서 정리)
--
-- 기존 설정 이전 규칙
--   * logCh_id      -> member  (member_join, member_leave)
--   * msg_delete    -> message (message_delete, message_bulk_delete)
--   * msg_update    -> message (message_update)
--     카테고리마다 채널이 하나이므로 삭제·수정 채널이 다르면 삭제 채널을 사용
--   * voiceLogCh_id -> voice   (voice_join, voice_leave, voice_move)
--   * 봇 무시는 기존 동작대로 끔 (메시지는 봇 메시지를 저장하지 않으므로 항상 켬)
--
-- 실행: mysql mcbot < db/migration/003_guild_log_settings.sql   (봇을 끈 상태에서)

SET time_zone = '+00:00';

CREATE TABLE IF NOT EXISTS guild_log_settings (
    guild_id           BIGINT UNSIGNED NOT NULL,
    default_channel_id BIGINT UNSIGNED NULL     COMMENT '카테고리에 채널이 없을 때 쓰는 기본 로그 채널',
    updated_at         DATETIME(3)     NOT NULL COMMENT 'UTC',
    updated_by         BIGINT UNSIGNED NULL     COMMENT '저장한 사용자, 이전·자동 정리는 NULL',
    PRIMARY KEY (guild_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS guild_log_categories (
    guild_id    BIGINT UNSIGNED NOT NULL,
    category    VARCHAR(32)     NOT NULL COMMENT 'message, member, voice',
    enabled     TINYINT(1)      NOT NULL DEFAULT 0,
    channel_id  BIGINT UNSIGNED NULL     COMMENT 'NULL이면 기본 로그 채널',
    events      VARCHAR(255)    NOT NULL COMMENT '쉼표로 구분한 이벤트 키',
    ignore_bots TINYINT(1)      NOT NULL DEFAULT 0,
    PRIMARY KEY (guild_id, category),
    KEY idx_guild_log_categories_channel (channel_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS guild_log_excluded_channels (
    guild_id   BIGINT UNSIGNED NOT NULL,
    category   VARCHAR(32)     NOT NULL,
    channel_id BIGINT UNSIGNED NOT NULL,
    PRIMARY KEY (guild_id, category, channel_id),
    KEY idx_guild_log_excluded_channel (channel_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- 기존 설정 이전 (숫자가 아닌 값은 없는 것으로 취급)
INSERT IGNORE INTO guild_log_categories (guild_id, category, enabled, channel_id, events, ignore_bots)
SELECT CAST(guild_id AS UNSIGNED), 'member', 1, CAST(logCh_id AS UNSIGNED), 'member_join,member_leave', 0
FROM guild_config
WHERE guild_id REGEXP '^[0-9]+$' AND logCh_id REGEXP '^[0-9]+$';

INSERT IGNORE INTO guild_log_categories (guild_id, category, enabled, channel_id, events, ignore_bots)
SELECT CAST(guild_id AS UNSIGNED), 'message', 1,
       CAST(IF(msg_delete REGEXP '^[0-9]+$', msg_delete, msg_update) AS UNSIGNED),
       CONCAT_WS(',',
                 IF(msg_delete REGEXP '^[0-9]+$', 'message_delete', NULL),
                 IF(msg_update REGEXP '^[0-9]+$', 'message_update', NULL),
                 IF(msg_delete REGEXP '^[0-9]+$', 'message_bulk_delete', NULL)),
       1
FROM guild_config
WHERE guild_id REGEXP '^[0-9]+$' AND (msg_delete REGEXP '^[0-9]+$' OR msg_update REGEXP '^[0-9]+$');

INSERT IGNORE INTO guild_log_categories (guild_id, category, enabled, channel_id, events, ignore_bots)
SELECT CAST(guild_id AS UNSIGNED), 'voice', 1, CAST(voiceLogCh_id AS UNSIGNED), 'voice_join,voice_leave,voice_move', 0
FROM guild_config
WHERE guild_id REGEXP '^[0-9]+$' AND voiceLogCh_id REGEXP '^[0-9]+$';

INSERT IGNORE INTO guild_log_settings (guild_id, default_channel_id, updated_at)
SELECT DISTINCT guild_id, NULL, UTC_TIMESTAMP(3)
FROM guild_log_categories;
