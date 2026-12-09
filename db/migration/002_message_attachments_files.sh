#!/usr/bin/env bash
# 002 (2/2): 디스크의 첨부파일을 message_attachments와 맞춥니다.
#   * 기록이 있는 파일: storage_path, size_bytes, stored_at 채움
#   * 기록 없이 디스크에만 있는 파일: discord_id = NULL로 새로 등록
#     (해당 메시지가 messages에 있는 경우만)
#   * 경로(길드/채널)로 messages.guild_id가 비어 있으면 채움
#
# 디렉터리 구조: <ATTACHMENT_DIR>/<guild>/<channel>/<message>/<file>
# 사용법: db/migration/002_message_attachments_files.sh /home/mchdf/discord [schema]
set -euo pipefail

ROOT="${1:?ATTACHMENT_DIR 경로를 지정하세요}"
SCHEMA="${2:-mcbot}"
ROOT="${ROOT%/}"

{
  echo "SET time_zone = '+00:00';"
  echo "CREATE TEMPORARY TABLE disk_files (
          guild_id BIGINT UNSIGNED NOT NULL, channel_id BIGINT UNSIGNED NOT NULL,
          message_id BIGINT UNSIGNED NOT NULL, file_name VARCHAR(255) NOT NULL,
          size_bytes BIGINT UNSIGNED NOT NULL, mtime BIGINT NOT NULL,
          KEY (message_id)) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;"
  # 파일 이름은 hex로 넘겨 SQL 이스케이프 문제를 피함
  find "$ROOT" -mindepth 4 -maxdepth 4 -type f -printf '%P\t%s\t%T@\n' |
    while IFS=$'\t' read -r rel size mtime; do
      IFS=/ read -r guild channel message name <<< "$rel"
      [[ $guild =~ ^[0-9]+$ && $channel =~ ^[0-9]+$ && $message =~ ^[0-9]+$ ]] || continue
      hex=$(printf '%s' "$name" | od -An -tx1 -v | tr -d ' \n')
      printf "INSERT INTO disk_files VALUES (%s,%s,%s,CONVERT(UNHEX('%s') USING utf8mb4),%s,%s);\n" \
        "$guild" "$channel" "$message" "$hex" "$size" "${mtime%.*}"
    done

  cat <<'SQL'
UPDATE message_attachments a
JOIN disk_files f ON f.message_id = a.message_id AND f.file_name = a.file_name
SET a.storage_path = CONCAT(f.guild_id, '/', f.channel_id, '/', f.message_id, '/', f.file_name),
    a.size_bytes   = f.size_bytes,
    a.stored_at    = FROM_UNIXTIME(f.mtime)
WHERE a.kind = 'ATTACHMENT' AND a.storage_path IS NULL;

INSERT INTO message_attachments (message_id, discord_id, kind, file_name, size_bytes, storage_path, stored_at)
SELECT f.message_id, NULL, 'ATTACHMENT', f.file_name, f.size_bytes,
       CONCAT(f.guild_id, '/', f.channel_id, '/', f.message_id, '/', f.file_name),
       FROM_UNIXTIME(f.mtime)
FROM disk_files f
JOIN messages m ON m.id = f.message_id
WHERE NOT EXISTS (SELECT 1 FROM message_attachments a
                  WHERE a.message_id = f.message_id AND a.file_name = f.file_name);

UPDATE messages m
JOIN (SELECT DISTINCT channel_id, guild_id FROM disk_files) d ON d.channel_id = m.channel_id
SET m.guild_id = d.guild_id
WHERE m.guild_id IS NULL;

-- 임시 테이블은 한 쿼리에서 두 번 참조할 수 없어 나눠서 집계
SELECT COUNT(*) INTO @disk_files FROM disk_files;
SELECT COUNT(*) INTO @unmatched FROM disk_files f WHERE NOT EXISTS (
    SELECT 1 FROM message_attachments a WHERE a.message_id = f.message_id AND a.file_name = f.file_name);
SELECT @disk_files AS disk_files,
       (SELECT COUNT(*) FROM message_attachments WHERE storage_path IS NOT NULL) AS stored_files,
       (SELECT COUNT(*) FROM message_attachments WHERE discord_id IS NULL) AS recovered,
       @unmatched AS unmatched;
SQL
} | mysql "$SCHEMA"
