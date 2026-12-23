-- 012: guild_ticket_settings, guild_ticket_buttons, guild_ticket_roles + ticket_channel 컬럼 추가
--   티켓을 한 서버 전용에서 모든 서버가 쓰는 기능으로 바꾸면서, 코드에 박혀 있던 값을 서버마다 저장함.
--   * guild_ticket_settings: 안내문(패널), 티켓을 만들 카테고리, 대화 기록을 스레드로 남길 채널
--   * guild_ticket_buttons : 안내문의 버튼(서버마다 최대 5개)과 그 버튼으로 연 티켓의 안내문
--   * guild_ticket_roles   : CREATOR 티켓을 만들 수 있는 역할(없으면 모두) / STAFF 모든 티켓을 보는 담당 역할
--                            MENTION 버튼별로 티켓이 열리면 멘션할 역할 (button_id가 있는 것은 이것뿐)
--   * ticket_channel의 새 컬럼은 INVISIBLE. 예전 버전이 컬럼 이름 없이 INSERT ... VALUES(?,?,?,?,?)를 쓰기 때문에,
--     이렇게 해야 새 버전을 띄우기 전까지, 그리고 예전 버전으로 되돌려도 티켓이 그대로 동작함.
--   * 예전 버전이 만든 티켓(guild_id NULL)은 새 버전이 시작할 때 채움.
--   * 기존 서버(CounterOnline)의 문구 · 버튼 · 역할 · 채널을 옮겨 담음. legacy_type은 이미 올라가 있는
--     예전 안내문의 버튼(btn:manage:ticket-...)을 새 버튼에 이어 주는 값.
--   * 새 버전을 배포하기 전에 실행할 것. 봇이 길드에서 나가면 그 길드의 설정은 지워짐.
--
-- 실행: mysql mcbot < db/migration/012_guild_tickets.sql

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS guild_ticket_settings (
    guild_id          BIGINT UNSIGNED NOT NULL,
    enabled           TINYINT(1)      NOT NULL DEFAULT 0,
    panel_title       VARCHAR(256)    NOT NULL,
    panel_description TEXT            NOT NULL,
    category_id       BIGINT UNSIGNED NULL COMMENT '티켓 채널을 만들 카테고리, NULL이면 카테고리 없이',
    log_channel_id    BIGINT UNSIGNED NULL COMMENT '대화 기록 스레드를 만들 채널, NULL이면 기록하지 않음',
    panel_channel_id  BIGINT UNSIGNED NULL COMMENT '안내문을 올린 채널',
    panel_message_id  BIGINT UNSIGNED NULL COMMENT '올린 안내문 메시지',
    updated_at        DATETIME(3)     NOT NULL COMMENT 'UTC',
    updated_by        BIGINT UNSIGNED NULL COMMENT '저장한 사용자, 이전은 NULL',
    PRIMARY KEY (guild_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS guild_ticket_buttons (
    id             BIGINT UNSIGNED  NOT NULL AUTO_INCREMENT COMMENT 'Discord 버튼 ID에 들어가므로 다시 쓰지 않음',
    guild_id       BIGINT UNSIGNED  NOT NULL,
    position       TINYINT UNSIGNED NOT NULL,
    label          VARCHAR(80)      NOT NULL,
    emoji          VARCHAR(100)     NULL COMMENT '유니코드 이모지 또는 <:이름:ID>',
    ticket_title   VARCHAR(256)     NOT NULL,
    ticket_message TEXT             NOT NULL,
    legacy_type    VARCHAR(10)      NULL COMMENT '예전 TicketType. 이전한 버튼에만 있음',
    PRIMARY KEY (id),
    KEY idx_guild_ticket_buttons_guild (guild_id, position)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS guild_ticket_roles (
    guild_id  BIGINT UNSIGNED                     NOT NULL,
    kind      ENUM ('CREATOR', 'STAFF', 'MENTION') NOT NULL,
    button_id BIGINT UNSIGNED                     NOT NULL DEFAULT 0 COMMENT 'MENTION이 아니면 0',
    role_id   BIGINT UNSIGNED                     NOT NULL,
    PRIMARY KEY (guild_id, kind, button_id, role_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------- 기존 서버 이전

INSERT IGNORE INTO guild_ticket_settings
    (guild_id, enabled, panel_title, panel_description, category_id, log_channel_id, updated_at)
VALUES (534586842079821824, 1, 'CounterOnline Ticket Support',
'카운터온라인 티켓 채널에 오신것을 환영합니다!
티켓 서비스는 플레이어분의 문의를 다른 문의와 섞이지 않게 하여 더 정확하고 빠른 확인 및 답변을 제공하고 있습니다.
서비스를 이용하시기 전에, 아래의 유의 사항을 확인 하시기 바랍니다!

**[ 유의사항 ]**
- 서버와 관련되지 않는 문의를 하거나 서비스를 오남용 하는 경우, 타임아웃 혹은 게임정지 및 디스코드 인증 회수 처리합니다.
- 문의하시려는 내용에 맞는 티켓을 열어주시기 바랍니다.',
        848908054569418782, 934571351749054494, UTC_TIMESTAMP(3));

INSERT INTO guild_ticket_buttons (guild_id, position, label, emoji, ticket_title, ticket_message, legacy_type)
SELECT 534586842079821824, b.position, b.label, b.emoji, b.ticket_title, b.ticket_message, b.legacy_type
FROM (
    SELECT 0 AS position, '일반 문의' AS label, '📩' AS emoji, '문의 티켓을 오픈하였습니다.' AS ticket_title,
'문의하시기 전에 아래의 유의 사항을 꼭 읽어주시기 바랍니다.

**[ 유의 사항 ]**
- 운영진도 플레이어분과 같은 한 명의 사람입니다. 서로 간의 상호존중을 부탁드립니다.
- 해당 채널은 일반 문의를 하는 채널입니다. 소명문이나. 채팅 불가 관련 문의는 해당 서비스를 이용해주세요.
- 운영진을 향한 일방적인 비난, 욕설 및 장난 섞인 발언은 즉시 영구 정지 조치합니다.
- 모든 문의는 티켓 서비스의 질 향상을 위해 기록되고 있음을 미리 알립니다.' AS ticket_message, 'SUPPORT' AS legacy_type
    UNION ALL
    SELECT 1, '이용 정지 소명', '📝', '이용 정지 소명 티켓을 오픈하였습니다.',
'문의하시기 전에 아래의 유의 사항을 꼭 읽어주시기 바랍니다.

**[ 유의 사항 ]**
- 운영진도 플레이어분과 같은 한 명의 사람입니다. 서로 간의 상호존중을 부탁드립니다.
- 운영진을 향한 일방적인 비난, 욕설 및 장난 섞인 발언은 즉시 영구 정지 조치합니다.
- 모든 문의는 티켓 서비스의 질 향상을 위해 기록되고 있음을 미리 알립니다.

- 이용 정지에 대한 소명은 최소 400자 내외로 최대한 육하원칙에 맞게끔 작성해주시기를 바랍니다.
- 운영진의 확인이 조금 늦을 수 있습니다. 이 점, 양해 부탁드립니다.', 'HANSEI'
    UNION ALL
    SELECT 2, '채팅 정지 문의', '😶', '채팅 정지 문의 티켓을 오픈하였습니다.',
'문의하시기 전에 아래의 유의 사항을 꼭 읽어주시기 바랍니다.

**[ 유의 사항 ]**
- 채팅의 문맥상 고의가 아니었더라도, 경우에 따라 해명이 필요할 수 있습니다.
- 자신의 마지막 채팅을 기억한다면, 해당 채팅에 대한 해명을 해주시면 빠른 처리가 가능합니다.', 'GAME_CHAT'
    UNION ALL
    SELECT 3, '스킨 지원 문의', '🖌️', '스킨, 모델 지원 문의 티켓을 오픈하였습니다.',
'문의하시기 전에 아래의 유의 사항을 꼭 읽어주시기 바랍니다.

**[ 유의 사항 ]**
- 해당 티켓은 담당 운영진의 확인 및 서버 적용 전까지 닫지 않습니다.
- 스킨 지원을 하실때에는 `원본무기, 제출하신 스킨 이름` 을 작성해주시고 해당 모델링 파일을 `(bbmodel)` 파일로 제출해주세요.
- 스킨 지원 조건은 아래와 같습니다.

**[ 지원 조건 ]**
```엘리먼트 - 200개 이하
텍스쳐 - 1024px 이하```
- 본 조건으로 모델링 심사 제한이 설정되어 있지만, 일부 추가적인 조건으로 인해 제출하신 모델링 심사가 제한될 수 있습니다.', 'SERVE'
) b
WHERE NOT EXISTS (SELECT 1 FROM guild_ticket_buttons existing WHERE existing.guild_id = 534586842079821824);

INSERT IGNORE INTO guild_ticket_roles (guild_id, kind, button_id, role_id)
VALUES (534586842079821824, 'STAFF', 0, 534588186546929679),
       (534586842079821824, 'STAFF', 0, 869524858663493632),
       (534586842079821824, 'STAFF', 0, 679015675221770282),
       (534586842079821824, 'STAFF', 0, 679014559373066240);

-- ---------------------------------------------------------------- 열려 있는 티켓

ALTER TABLE ticket_channel
    ADD COLUMN guild_id       BIGINT UNSIGNED NULL INVISIBLE,
    ADD COLUMN button_id      BIGINT UNSIGNED NULL INVISIBLE COMMENT 'guild_ticket_buttons.id. 버튼을 지워도 남음',
    ADD COLUMN log_channel_id BIGINT UNSIGNED NULL INVISIBLE COMMENT '기록 스레드가 있는 채널',
    ADD KEY idx_ticket_channel_member (guild_id, member_id);

-- 지금까지는 티켓을 이 서버에서만 만들 수 있었음
-- (ticket_channel의 콜레이션이 새 테이블과 다르면 비교에서 오류(1267)가 나므로 맞춰서 비교)
UPDATE ticket_channel t
    LEFT JOIN guild_ticket_buttons b ON b.guild_id = 534586842079821824
        AND b.legacy_type = CONVERT(t.type USING utf8mb4) COLLATE utf8mb4_unicode_ci
SET t.guild_id       = 534586842079821824,
    t.button_id      = b.id,
    t.log_channel_id = 934571351749054494
WHERE t.guild_id IS NULL;
