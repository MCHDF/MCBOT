-- 005: users.name 길이 확장
--   Discord 사용자명은 최대 32자인데 users.name이 varchar(30)이라,
--   31~32자 이름을 가진 유저는 INSERT가 실패해 XP가 저장되지 않았음
--   (메모리에만 있다가 1분마다 도는 UPDATE가 0행에 적용됨).
--   * 기존 데이터는 그대로 (최장 25자)
--
-- 실행: mysql mcbot < db/migration/005_users_name_length.sql

ALTER TABLE users
    MODIFY COLUMN name VARCHAR(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL;
