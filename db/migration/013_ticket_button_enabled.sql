-- 013: guild_ticket_buttons.enabled
--   티켓 안내문의 버튼을 지우지 않고 하나씩 켜고 끌 수 있게 하는 컬럼.
--   1 = 사용(기본값), 0 = 끔 (안내문에 눌리지 않는 버튼으로 남고, 새 티켓을 만들 수 없음).
--   * 새 버전을 배포하기 전에 실행할 것. 컬럼이 없으면 새 버전이 티켓 설정을 읽지 못해
--     모든 서버에서 티켓을 만들거나 설정할 수 없음.
--   * 이미 있는 버튼은 모두 켜진 채로 남음. 예전 버전은 이 컬럼을 쓰지 않으므로 먼저 실행해도 그대로 동작함.
--
-- 실행: mysql mcbot < db/migration/013_ticket_button_enabled.sql

ALTER TABLE guild_ticket_buttons
    ADD COLUMN enabled TINYINT(1) NOT NULL DEFAULT 1 AFTER position;
