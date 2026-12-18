-- 006: guild_config.exceptionCh_id 제거
--   금칙어·스팸 필터 기능을 없앴음 (Discord의 AutoMod가 같은 기능을 제공).
--   이 컬럼은 필터 예외 채널을 담던 자리인데, 불러오는 코드가 없어 모든 행이 NULL이었음.
--   * 이 컬럼을 읽거나 쓰지 않는 버전(1.1.7 이상)을 배포한 뒤에 실행할 것.
--     이전 버전은 30초마다 이 컬럼에 UPDATE를 하므로, 먼저 지우면 길드 설정 저장이 실패함.
--
-- 실행: mysql mcbot < db/migration/006_drop_filter_exception_channel.sql

ALTER TABLE guild_config
    DROP COLUMN exceptionCh_id;
