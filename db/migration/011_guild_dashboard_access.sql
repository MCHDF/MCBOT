-- 011: guild_dashboard_access
--   서버 소유자가 관리 홈페이지(대시보드) 접근을 허락한 역할과 유저.
--   * 소유자는 항상 접근할 수 있으므로 여기에 기록하지 않음
--   * 행이 없으면 지금처럼 소유자만 접근할 수 있음
--   * 허락받은 사람은 서버 설정을 보고 바꿀 수 있지만, 접근 권한 자체는 소유자만 바꿀 수 있음
--   * 새 버전을 배포하기 전에 실행할 것.
--     테이블이 없어도 소유자는 계속 쓸 수 있지만, 접근 권한 화면은 오류를 보여 줌
--   * 봇이 길드에서 나가면 그 길드의 행은 지워짐
--
-- 실행: mysql mcbot < db/migration/011_guild_dashboard_access.sql

CREATE TABLE IF NOT EXISTS guild_dashboard_access (
    guild_id    BIGINT UNSIGNED       NOT NULL,
    target_type ENUM ('ROLE', 'USER') NOT NULL,
    target_id   BIGINT UNSIGNED       NOT NULL COMMENT '역할 또는 유저 ID',
    created_at  DATETIME(3)           NOT NULL COMMENT 'UTC',
    created_by  BIGINT UNSIGNED       NOT NULL COMMENT '허락한 소유자',
    PRIMARY KEY (guild_id, target_type, target_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
