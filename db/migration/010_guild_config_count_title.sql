-- 010: guild_config.count_title
--   대시보드에서 멤버 카운트 채널을 껐을 때, 그때 쓰던 채널 제목을 기억해 두는 컬럼.
--   끄면 guild_count_member 행이 지워져 제목도 함께 사라지므로, 다시 켤 때 제목을 새로 입력해야 했음.
--   NULL = 기억해 둔 제목 없음 (다시 켜면 기본 제목 "멤버 수 :").
--   * 새 버전을 배포하기 전에 실행할 것.
--     컬럼이 없어도 봇은 동작하지만(시작 로그에 경고), 기억한 제목은 메모리에만 남아 재시작하면 사라짐.
--   * 봇이 길드에서 나가면 guild_config 행이 지워지므로 기억한 제목도 함께 사라짐.
--   * 길이는 guild_count_member.channel_title(varchar(50))에 맞춤.
--
-- 실행: mysql mcbot < db/migration/010_guild_config_count_title.sql

ALTER TABLE guild_config
    ADD COLUMN count_title VARCHAR(50) NULL DEFAULT NULL;
