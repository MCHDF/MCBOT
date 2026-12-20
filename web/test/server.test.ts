import assert from "node:assert/strict";
import type { AddressInfo } from "node:net";
import { after, before, test } from "node:test";
import express from "express";
import { createApp } from "../server/app.js";
import { loadConfig, type Config } from "../server/config.js";
import { parseCookies, Sealer } from "../server/session.js";

const BOT_TOKEN = "b".repeat(40);
const OWNER = "111";
const GUILD = "999";

/** 가짜 봇 API와 가짜 Discord가 받은 요청 */
const seen: { bot: string[]; putBodies: unknown[] } = { bot: [], putBodies: [] };
let discordGuildsStatus = 200;
let web: string;
const servers: { close(): void }[] = [];

function listen(app: express.Express): Promise<string> {
  return new Promise((resolve) => {
    const server = app.listen(0, "127.0.0.1", () => {
      servers.push(server);
      resolve(`http://127.0.0.1:${(server.address() as AddressInfo).port}`);
    });
  });
}

before(async () => {
  const bot = express();
  bot.use(express.json());
  bot.use((req, res, next) => {
    seen.bot.push(`${req.method} ${req.path} user=${req.headers["x-user-id"] ?? "-"}`);
    if (req.headers.authorization !== `Bearer ${BOT_TOKEN}`) {
      res.status(401).json({});
      return;
    }
    next();
  });
  bot.get("/api/meta", (_req, res) => res.json({ name: "MCBOT", avatarUrl: "", inviteUrl: "https://invite", guildCount: 3 }));
  bot.get("/api/users/:id/guilds", (req, res) =>
    res.json(req.params.id === OWNER ? [{ id: GUILD, name: "내 서버", iconUrl: null, memberCount: 10 }] : []));
  bot.get("/api/guilds/:id", (req, res) => {
    if (req.headers["x-user-id"] !== OWNER) {
      res.status(403).json({ error: "not_owner", message: "서버 소유자만 설정을 바꿀 수 있어요.", problems: [] });
      return;
    }
    res.json({ guild: { id: req.params.id } });
  });
  bot.put("/api/guilds/:id/:setting", (req, res) => {
    seen.putBodies.push(req.body);
    res.json({ infoOthers: false });
  });

  const discord = express();
  discord.use(express.urlencoded({ extended: false }));
  discord.post("/oauth2/token", (req, res) => {
    if (req.body.code !== "good" || req.body.client_secret !== "secret") {
      res.status(400).json({});
      return;
    }
    res.json({ access_token: "access-" + OWNER, expires_in: 604800, scope: "identify guilds" });
  });
  discord.post("/oauth2/token/revoke", (_req, res) => res.json({}));
  discord.get("/users/@me", (_req, res) => res.json({ id: OWNER, username: "owner", global_name: "소유자", avatar: null }));
  discord.get("/users/@me/guilds", (_req, res) =>
    res.status(discordGuildsStatus).json([
      { id: GUILD, name: "내 서버", icon: null, owner: true },
      { id: "888", name: "봇 없는 서버", icon: "abc", owner: true },
      { id: "777", name: "남의 서버", icon: null, owner: false },
    ]));

  const config: Config = {
    port: 0,
    publicUrl: "http://web.test",
    discordClientId: "client",
    discordClientSecret: "secret",
    discordApiUrl: await listen(discord),
    discordAuthorizeUrl: "https://discord.test/authorize",
    sessionSecret: "s".repeat(40),
    botApiUrl: await listen(bot),
    botApiToken: BOT_TOKEN,
    supportUrl: null,
    clientDir: null,
  };
  web = await listen(createApp(config));
});

after(() => servers.forEach((server) => server.close()));

function setCookies(response: Response): Record<string, string> {
  return parseCookies(response.headers.getSetCookie().map((line) => line.split(";")[0]).join("; "));
}

const get = (path: string, cookie = "") => fetch(web + path, { redirect: "manual", headers: { cookie } });

/** 로그인 과정을 끝까지 밟고 세션 쿠키를 돌려준다. */
async function login(): Promise<string> {
  const start = await get("/auth/login");
  const state = new URL(start.headers.get("location")!).searchParams.get("state")!;
  const callback = await get(`/auth/callback?code=good&state=${state}`, `mcbot_oauth_state=${setCookies(start).mcbot_oauth_state}`);
  assert.equal(callback.headers.get("location"), "/servers");
  return `mcbot_session=${setCookies(callback).mcbot_session}`;
}

test("로그인 주소는 identify, guilds 권한과 콜백 주소를 담는다", async () => {
  const response = await get("/auth/login");
  assert.equal(response.status, 302);
  const url = new URL(response.headers.get("location")!);
  assert.equal(url.origin + url.pathname, "https://discord.test/authorize");
  assert.equal(url.searchParams.get("redirect_uri"), "http://web.test/auth/callback");
  assert.equal(url.searchParams.get("scope"), "identify guilds");
  assert.equal(url.searchParams.get("state"), setCookies(response).mcbot_oauth_state);
  assert.match(response.headers.getSetCookie()[0], /HttpOnly; SameSite=Lax/);
});

test("state가 다르거나 없으면 로그인되지 않는다", async () => {
  const start = await get("/auth/login");
  const stateCookie = `mcbot_oauth_state=${setCookies(start).mcbot_oauth_state}`;
  for (const [path, cookie] of [
    ["/auth/callback?code=good&state=wrong", stateCookie],
    ["/auth/callback?code=good&state=anything", ""],
    ["/auth/callback?code=bad&state=" + setCookies(start).mcbot_oauth_state, stateCookie],
  ]) {
    const response = await get(path, cookie);
    assert.equal(response.headers.get("location"), "/?login=failed", path);
    assert.equal(setCookies(response).mcbot_session, undefined, path);
  }
  const cancelled = await get("/auth/callback?error=access_denied", stateCookie);
  assert.equal(cancelled.headers.get("location"), "/?login=cancelled");
});

test("로그인하지 않으면 API와 관리 화면 주소가 막힌다", async () => {
  assert.equal((await get("/api/servers")).status, 401);
  assert.equal((await get(`/api/servers/${GUILD}`)).status, 401);
  assert.equal((await get("/api/servers", "mcbot_session=forged")).status, 401);
  for (const path of ["/servers", `/servers/${GUILD}`, `/servers/${GUILD}/log`]) {
    const response = await get(path);
    assert.equal(response.status, 302, path);
    assert.equal(response.headers.get("location"), "/", path);
  }
  const session = await (await get("/api/session")).json();
  assert.equal(session.user, null);
  assert.equal(session.bot.inviteUrl, "https://invite");
});

test("만료된 세션은 받지 않는다", async () => {
  const expired = new Sealer("s".repeat(40)).seal({ userId: OWNER, name: "x", avatarUrl: null, accessToken: "t", expiresAt: Date.now() - 1 });
  assert.equal((await get("/api/servers", `mcbot_session=${expired}`)).status, 401);
  const otherKey = new Sealer("x".repeat(40)).seal({ userId: OWNER, name: "x", avatarUrl: null, accessToken: "t", expiresAt: Date.now() + 60_000 });
  assert.equal((await get("/api/servers", `mcbot_session=${otherKey}`)).status, 401);
});

test("로그인하면 소유한 서버만 보이고, 봇이 없는 서버는 따로 표시된다", async () => {
  const cookie = await login();
  const session = await (await get("/api/session", cookie)).json();
  assert.deepEqual(session.user, { id: OWNER, name: "소유자", avatarUrl: null });
  assert.equal(JSON.stringify(session).includes("access-"), false, "액세스 토큰이 브라우저로 나가면 안 됨");

  const { servers } = await (await get("/api/servers", cookie)).json();
  assert.deepEqual(servers, [
    { id: GUILD, name: "내 서버", iconUrl: null, memberCount: 10, botPresent: true },
    { id: "888", name: "봇 없는 서버", iconUrl: "https://cdn.discordapp.com/icons/888/abc.png?size=96", memberCount: null, botPresent: false },
  ]);
});

test("주소를 직접 입력해도 소유하지 않은 서버의 관리 화면으로 갈 수 없다", async () => {
  const cookie = await login();
  for (const path of ["/servers/888", "/servers/777/log", "/servers/abc", "/servers/12345678901234567890123"]) {
    const response = await get(path, cookie);
    assert.equal(response.status, 302, path);
    assert.equal(response.headers.get("location"), "/servers", path);
  }
  // 소유한 서버와 서버 목록은 통과 (화면 파일은 이 테스트에서 서빙하지 않으므로 404)
  assert.equal((await get(`/servers/${GUILD}/log`, cookie)).status, 404);
  assert.equal((await get("/servers", cookie)).status, 404);
});

test("서버 조회와 저장은 로그인한 사용자의 ID로 봇에 전달된다", async () => {
  const cookie = await login();
  seen.bot.length = 0;
  assert.equal((await get(`/api/servers/${GUILD}`, cookie)).status, 200);
  assert.equal((await get("/api/servers/not-a-number", cookie)).status, 404);

  const put = (path: string, headers: Record<string, string>, body = '{"allowed":false}') =>
    fetch(web + path, { method: "PUT", headers: { cookie, "content-type": "application/json", ...headers }, body });

  assert.equal((await put(`/api/servers/${GUILD}/info-others`, {})).status, 403, "CSRF 헤더 없이는 거부");
  assert.equal((await put(`/api/servers/${GUILD}/unknown`, { "x-mcbot-request": "1" })).status, 404);
  assert.equal((await put(`/api/servers/${GUILD}/info-others`, { "x-mcbot-request": "1" }, "{broken")).status, 400);
  const saved = await put(`/api/servers/${GUILD}/info-others`, { "x-mcbot-request": "1" });
  assert.equal(saved.status, 200);
  assert.deepEqual(await saved.json(), { infoOthers: false });
  assert.deepEqual(seen.putBodies.at(-1), { allowed: false });
  assert.deepEqual(seen.bot, [
    `GET /api/guilds/${GUILD} user=${OWNER}`,
    `PUT /api/guilds/${GUILD}/info-others user=${OWNER}`,
  ]);
});

test("Discord 토큰이 더는 안 통하면 로그아웃시킨다", async () => {
  const cookie = await login();
  await fetch(web + "/auth/logout", { method: "POST", headers: { cookie, "x-mcbot-request": "1" } }); // 캐시 비우기
  discordGuildsStatus = 401;
  try {
    const response = await get("/api/servers", cookie);
    assert.equal(response.status, 401);
    assert.equal(setCookies(response).mcbot_session, "");
  } finally {
    discordGuildsStatus = 200;
  }
});

test("로그아웃은 CSRF 헤더가 필요하고 쿠키를 지운다", async () => {
  const cookie = await login();
  assert.equal((await fetch(web + "/auth/logout", { method: "POST", headers: { cookie } })).status, 403);
  const response = await fetch(web + "/auth/logout", { method: "POST", headers: { cookie, "x-mcbot-request": "1" } });
  assert.equal(response.status, 200);
  assert.match(response.headers.getSetCookie()[0], /^mcbot_session=; .*Max-Age=0/);
});

test("봇에 연결하지 못하면 502로 알린다", async () => {
  const down = createApp({
    port: 0, publicUrl: "http://web.test", discordClientId: "c", discordClientSecret: "s",
    discordApiUrl: "http://127.0.0.1:1", discordAuthorizeUrl: "https://discord.test/authorize",
    sessionSecret: "s".repeat(40), botApiUrl: "http://127.0.0.1:1", botApiToken: BOT_TOKEN, supportUrl: null, clientDir: null,
  });
  const url = await listen(down);
  const cookie = "mcbot_session=" + new Sealer("s".repeat(40)).seal({ userId: OWNER, name: "x", avatarUrl: null, accessToken: "t", expiresAt: Date.now() + 60_000 });
  const response = await fetch(`${url}/api/servers/${GUILD}`, { headers: { cookie } });
  assert.equal(response.status, 502);
  assert.equal((await response.json()).error, "bot_unavailable");
  assert.equal((await (await fetch(`${url}/api/session`)).json()).bot, null);
});

test("설정값을 확인한다", () => {
  const env = {
    PUBLIC_URL: "https://mcbot.example/", DISCORD_CLIENT_ID: "1", DISCORD_CLIENT_SECRET: "2",
    SESSION_SECRET: "s".repeat(32), BOT_API_URL: "http://127.0.0.1:8090/", BOT_API_TOKEN: "t",
  };
  const config = loadConfig(env, null);
  assert.equal(config.publicUrl, "https://mcbot.example");
  assert.equal(config.botApiUrl, "http://127.0.0.1:8090");
  assert.equal(config.port, 8080);
  assert.throws(() => loadConfig({ ...env, SESSION_SECRET: "short" }, null), /32자/);
  assert.throws(() => loadConfig({ ...env, DISCORD_CLIENT_SECRET: "" }, null), /DISCORD_CLIENT_SECRET/);
  assert.throws(() => loadConfig({ ...env, PUBLIC_URL: "mcbot.example" }, null), /PUBLIC_URL/);
});

test("빌드된 화면은 모든 화면 주소에서 index.html 로 서빙된다", async () => {
  const { mkdtempSync, writeFileSync } = await import("node:fs");
  const { tmpdir } = await import("node:os");
  const { join } = await import("node:path");
  const clientDir = mkdtempSync(join(tmpdir(), "mcbot-client-"));
  writeFileSync(join(clientDir, "index.html"), "<!doctype html><title>MCBOT</title>");
  writeFileSync(join(clientDir, "app.js"), "console.log(1)");
  const url = await listen(createApp({
    port: 0, publicUrl: "http://web.test", discordClientId: "c", discordClientSecret: "s",
    discordApiUrl: "http://127.0.0.1:1", discordAuthorizeUrl: "https://discord.test/authorize",
    sessionSecret: "s".repeat(40), botApiUrl: "http://127.0.0.1:1", botApiToken: BOT_TOKEN, supportUrl: null, clientDir,
  }));
  for (const path of ["/", "/anything/else"]) {
    const response = await fetch(url + path);
    assert.equal(response.status, 200, path);
    assert.match(await response.text(), /<title>MCBOT<\/title>/, path);
  }
  assert.match((await fetch(url + "/app.js")).headers.get("content-type")!, /javascript/);
  assert.equal((await fetch(url + "/api/nope")).status, 404);
  assert.equal((await fetch(url + "/servers", { redirect: "manual" })).headers.get("location"), "/");
});
