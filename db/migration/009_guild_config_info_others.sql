-- 009: guild_config.info_others
--   /info로 다른 멤버의 정보를 볼 수 있는지를 길드별 설정으로 옮김 (/info-manager로 변경).
--   1 = 허용(기본값), 0 = 금지(자기 자신만 조회 가능).
--   지금까지는 코드가 ZBC 길드(.env의 ZBC_GUILD_ID)만 금지하고 있었음.
--   * 새 버전을 배포하기 전에 실행할 것.
--     컬럼이 없어도 봇은 동작하지만 모든 길드가 "허용"으로 동작하고(시작 로그에 경고),
--     /info-manager로 설정을 바꾸면 "저장하지 못했어요" 안내가 뜸.
--   * ZBC 길드는 기존 동작(금지)을 유지하도록 적용 직후에 직접 바꿀 것:
--       UPDATE guild_config SET info_others = 0 WHERE guild_id = '<ZBC_GUILD_ID>';
--   * 봇이 길드에서 나가면 guild_config 행이 지워지므로, 다시 들어오면 허용으로 돌아감.
--
-- 실행: mysql mcbot < db/migration/009_guild_config_info_others.sql

ALTER TABLE guild_config
    ADD COLUMN info_others TINYINT(1) NOT NULL DEFAULT 1;
