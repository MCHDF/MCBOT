-- 001: 메시지 저장 구조 개편
--   message (legacy) -> messages + message_revisions
--   * ID는 BIGINT UNSIGNED, 시각은 DATETIME(3) UTC
--   * 수정 시 이전 내용은 message_revisions에 쌓고, 삭제는 deleted_at만 기록
--   * 기존 message 테이블은 건드리지 않고 남겨 둠 (검증 후 별도 단계에서 정리)
--
-- 실행: mysql mcbot < db/migration/001_messages.sql   (봇을 끈 상태에서)

SET time_zone = '+00:00';

CREATE TABLE IF NOT EXISTS messages (
    id          BIGINT UNSIGNED NOT NULL,
    guild_id    BIGINT UNSIGNED NULL COMMENT 'legacy 행은 NULL일 수 있음 (봇 시작 시 채움)',
    channel_id  BIGINT UNSIGNED NOT NULL,
    author_id   BIGINT UNSIGNED NOT NULL,
    content     TEXT            NULL COMMENT '현재 내용, 첨부파일만 있으면 NULL',
    created_at  DATETIME(3)     NOT NULL COMMENT 'UTC',
    edited_at   DATETIME(3)     NULL     COMMENT 'UTC, 마지막 수정 시각',
    deleted_at  DATETIME(3)     NULL     COMMENT 'UTC, 삭제 감지 시각',
    PRIMARY KEY (id),
    KEY idx_messages_guild_created   (guild_id, created_at),
    KEY idx_messages_channel_created (channel_id, created_at),
    KEY idx_messages_author_created  (author_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS message_revisions (
    message_id  BIGINT UNSIGNED   NOT NULL,
    revision    SMALLINT UNSIGNED NOT NULL COMMENT '1부터 증가',
    content     TEXT              NULL     COMMENT '수정되기 전 내용',
    replaced_at DATETIME(3)       NOT NULL COMMENT 'UTC, 이 내용이 다음 내용으로 바뀐 시각',
    PRIMARY KEY (message_id, revision),
    CONSTRAINT fk_message_revisions_message
        FOREIGN KEY (message_id) REFERENCES messages (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- legacy 데이터 복사
--   created_at: Snowflake ID에서 계산 (ms 정밀도, Discord epoch 2015-01-01)
--   ID/작성자/채널이 숫자가 아닌 손상된 행은 제외
INSERT IGNORE INTO messages (id, channel_id, author_id, content, created_at, edited_at)
SELECT CAST(m.id AS UNSIGNED),
       CAST(m.channel AS UNSIGNED),
       CAST(m.author AS UNSIGNED),
       NULLIF(m.message, ''),
       FROM_UNIXTIME(((CAST(m.id AS UNSIGNED) >> 22) + 1420070400000) / 1000),
       IF(m.updateDate REGEXP '^[0-9]+$', FROM_UNIXTIME(CAST(m.updateDate AS UNSIGNED)), NULL)
FROM message m
WHERE m.id REGEXP '^[0-9]+$'
  AND m.channel REGEXP '^[0-9]+$'
  AND m.author REGEXP '^[0-9]+$';
