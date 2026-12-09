-- 002: 첨부파일 저장 구조 개편
--   attachments (legacy) -> message_attachments
--   * 첨부파일과 스티커를 kind로 구분
--   * 파일 위치는 저장 루트(ATTACHMENT_DIR) 기준 상대경로로 기록
--   * 메시지가 삭제돼도 파일은 남김 (보관 기간 정책은 별도로 정함)
--   * 기존 attachments 테이블은 건드리지 않고 남겨 둠
--
-- 실행 순서 (봇을 끈 상태에서):
--   1) mysql mcbot < db/migration/002_message_attachments.sql
--   2) db/migration/002_message_attachments_files.sh <ATTACHMENT_DIR>

SET time_zone = '+00:00';

CREATE TABLE IF NOT EXISTS message_attachments (
    id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    message_id   BIGINT UNSIGNED NOT NULL,
    discord_id   BIGINT UNSIGNED NULL COMMENT 'attachment/sticker ID, 디스크에서만 복구된 파일은 NULL',
    kind         ENUM ('ATTACHMENT', 'STICKER') NOT NULL,
    file_name    VARCHAR(255)    NOT NULL COMMENT '원래 파일 이름 (스티커는 이름)',
    url          VARCHAR(1024)   NULL     COMMENT '스티커 이미지 URL',
    content_type VARCHAR(127)    NULL,
    size_bytes   BIGINT UNSIGNED NULL,
    storage_path VARCHAR(512)    NULL     COMMENT 'ATTACHMENT_DIR 기준 상대경로, 저장되지 않았으면 NULL',
    stored_at    DATETIME(3)     NULL     COMMENT 'UTC, 파일 저장 시각',
    purged_at    DATETIME(3)     NULL     COMMENT 'UTC, 보관 기간 등으로 파일을 지운 시각',
    PRIMARY KEY (id),
    UNIQUE KEY uq_message_attachments_discord (message_id, discord_id),
    KEY idx_message_attachments_stored (stored_at),
    CONSTRAINT fk_message_attachments_message
        FOREIGN KEY (message_id) REFERENCES messages (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- 첨부파일만 있던 메시지는 messages 행이 없으므로 먼저 만듦
INSERT IGNORE INTO messages (id, channel_id, author_id, content, created_at)
SELECT CAST(a.id AS UNSIGNED),
       CAST(MIN(a.channel) AS UNSIGNED),
       CAST(MIN(a.author) AS UNSIGNED),
       NULL,
       FROM_UNIXTIME(((CAST(a.id AS UNSIGNED) >> 22) + 1420070400000) / 1000)
FROM attachments a
WHERE a.name NOT LIKE 'http%'
GROUP BY a.id;

-- 스티커 행은 저장 시 인자 순서 버그로 컬럼이 밀려 있음
--   id = 작성자, channel = 메시지 ID, author = 채널
INSERT IGNORE INTO messages (id, channel_id, author_id, content, created_at)
SELECT CAST(a.channel AS UNSIGNED),
       CAST(MIN(a.author) AS UNSIGNED),
       CAST(MIN(a.id) AS UNSIGNED),
       NULL,
       FROM_UNIXTIME(((CAST(a.channel AS UNSIGNED) >> 22) + 1420070400000) / 1000)
FROM attachments a
WHERE a.name LIKE 'http%'
GROUP BY a.channel;

-- 첨부파일 (파일 위치와 크기는 002_message_attachments_files.sh가 채움)
INSERT IGNORE INTO message_attachments (message_id, discord_id, kind, file_name)
SELECT CAST(a.id AS UNSIGNED), CAST(a.attachId AS UNSIGNED), 'ATTACHMENT', a.name
FROM attachments a
WHERE a.name NOT LIKE 'http%';

-- 스티커
INSERT IGNORE INTO message_attachments (message_id, discord_id, kind, file_name, url)
SELECT CAST(a.channel AS UNSIGNED), CAST(a.attachId AS UNSIGNED), 'STICKER',
       SUBSTRING_INDEX(a.name, '/', -1), a.name
FROM attachments a
WHERE a.name LIKE 'http%';
