# MCBOT 관리 홈페이지

서버 소유자가 브라우저에서 MCBOT 설정(로그, 멤버 수 채널, /info 공개 범위)을 바꾸는 홈페이지입니다.

```
브라우저 ──HTTPS──▶ 웹 서버 (web/, Node) ──HTTP(127.0.0.1)──▶ 봇 내부 API (Java, me.mchdf.mcbot.dashboard)
                      │ Discord 로그인(OAuth2)                    │ 메모리 설정 + DB 저장
```

- 웹 서버는 DB에 접속하지 않습니다. 봇이 메모리의 설정을 30초마다 DB에 덮어쓰기 때문에, 설정은 전부 봇의 내부 API를 거쳐
  저장합니다. 그래서 저장하면 재시작 없이 바로 적용됩니다.
- 설정을 볼 수 있는 사람은 **그 서버의 소유자뿐**입니다. 웹 서버와 봇이 각각 확인합니다.
- 로그인 정보는 암호화한 쿠키 하나에만 담습니다 (세션 저장소 없음).

## 1. Discord 개발자 포털

봇 애플리케이션 → **OAuth2**

1. **Client ID**, **Client Secret** 을 복사해 둡니다.
2. **Redirects** 에 `<PUBLIC_URL>/auth/callback` 을 등록합니다. 예: `https://mcbot.mchdf.moe/auth/callback`
   (개발용: `http://localhost:5173/auth/callback`)

로그인에 쓰는 scope 는 `identify`, `guilds` 이고 포털에서 따로 켤 것은 없습니다.

## 2. 봇 설정 (봇의 `.env`)

```
DASHBOARD_API_PORT=8090
DASHBOARD_API_TOKEN=<openssl rand -hex 32 로 만든 값>
# DASHBOARD_API_HOST=127.0.0.1   (기본값. 웹 서버가 다른 장비에 있을 때만 바꿀 것)
```

포트와 토큰이 모두 있어야 내부 API가 켜집니다. 이 API는 토큰만 알면 어떤 사용자로도 요청할 수 있으므로
**외부에 열지 말고**, 토큰은 웹 서버 외에 알려 주지 마세요.

## 3. 웹 서버 설정 (`web/.env`)

`.env.example` 을 `.env` 로 복사해 채웁니다. `BOT_API_TOKEN` 은 봇의 `DASHBOARD_API_TOKEN` 과 같은 값입니다.

## 4. 실행

Node 22 이상이 필요합니다.

```bash
cd web
npm ci
npm run build
npm start
```

리버스 프록시(nginx 예시)로 `PUBLIC_URL` 의 도메인을 웹 서버 포트에 연결합니다.

```nginx
server {
    listen 443 ssl;
    server_name mcbot.mchdf.moe;
    # ssl_certificate ...;

    location / {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header X-Forwarded-For $remote_addr;
    }
}
```

## 개발

| 명령 | 설명 |
| --- | --- |
| `npm run dev:mock` | Discord 앱·봇 없이 가짜 데이터로 화면을 띄웁니다 → http://localhost:5173 |
| `npm run dev` | `.env` 의 실제 Discord·봇에 연결합니다. `PUBLIC_URL=http://localhost:5173` 로 두세요 |
| `npm test` | 웹 서버 테스트 (로그인, 권한 확인, 봇 연동) |
| `npm run typecheck` | 타입 확인 |

## 주소

| 주소 | 설명 |
| --- | --- |
| `/` | 첫 화면 |
| `/servers` | 소유한 서버 목록 (로그인 필요) |
| `/servers/<서버 ID>`, `/log`, `/count-channel`, `/info` | 서버 설정 (소유자만) |
| `/auth/login`, `/auth/callback` | Discord 로그인 |

로그인하지 않았거나 소유하지 않은 서버의 주소를 직접 입력하면 첫 화면이나 서버 목록으로 돌아갑니다.

## 설정 항목을 추가할 때

1. 봇: `DashboardService` 에 조회·저장 로직, `DashboardApi` 에 경로를 추가합니다.
2. 웹 서버: `server/app.ts` 의 `SETTINGS` 에 경로 이름을 추가합니다.
3. 화면: `src/pages/sections/` 에 섹션을 만들고 `src/pages/Guild.tsx` 의 메뉴와 경로에 연결합니다.
