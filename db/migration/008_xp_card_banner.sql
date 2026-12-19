-- 008: users.xp_card_banner
--   "볼드 블록" XP 카드 테마의 배경 선택.
--   1 = 프로필 배너를 흐리게 깔아 배경으로 (배너가 없는 유저는 단색), 0 = 항상 강조 색 단색.
--   기존 유저는 1(지금까지의 동작)로 시작함.
--   * 적용 전에도 봇은 동작함: 배경은 배너로 보이고, 테마 · 색은 저장됨.
--     볼드 블록을 저장할 때만 배경 선택이 빠지므로 "저장하지 못했어요" 안내가 뜸.
--
-- 실행: mysql mcbot < db/migration/008_xp_card_banner.sql

ALTER TABLE users
    ADD COLUMN xp_card_banner TINYINT(1) NOT NULL DEFAULT 1;
