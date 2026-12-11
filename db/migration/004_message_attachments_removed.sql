-- 004: 수정으로 빠진 첨부파일 기록
--   message_attachments.removed_at 추가
--   * 메시지를 수정하면서 첨부를 지우면 그 시각을 기록 (행과 파일은 지우지 않음)
--   * 수정 로그는 removed_at이 비어 있던 첨부만 "제거됨"으로 보고, 다음 수정 때 같은 첨부를 다시 보고하지 않음
--   * 삭제 로그는 removed_at이 있는 첨부를 제외 (이미 수정 로그에 남음)
--   * 기존 행은 모두 NULL (빠진 적 없음)로 시작
--
-- 실행: mysql mcbot < db/migration/004_message_attachments_removed.sql

ALTER TABLE message_attachments
    ADD COLUMN removed_at DATETIME(3) NULL COMMENT 'UTC, 메시지 수정으로 첨부가 빠진 시각' AFTER stored_at;
