import { randomBytes, timingSafeEqual } from "node:crypto";
import path from "node:path";
import express, { type NextFunction, type Request, type Response } from "express";
import { Bot } from "./bot.js";
import type { Config } from "./config.js";
import { Discord, DiscordError, type DiscordGuild } from "./discord.js";
import { cookie, parseCookies, Sealer, type Session } from "./session.js";

const SESSION_COOKIE = "mcbot_session";
const STATE_COOKIE = "mcbot_oauth_state";
/** 브라우저의 다른 사이트는 이 헤더를 붙여 보낼 수 없다 (CORS를 열지 않았으므로). 설정 변경 요청의 CSRF 방지용 */
const CSRF_HEADER = "x-mcbot-request";
const SNOWFLAKE = /^[0-9]{1,20}$/;
const SETTINGS = new Set(["log", "count-channel", "info-others"]);
/** 소유한 서버 목록을 Discord에 다시 묻지 않는 시간. Discord 요청 제한에 걸리지 않게 함 */
const GUILD_CACHE_MS = 30_000;

interface OwnedBotGuild {
  id: string;
  name: string;
  iconUrl: string | null;
  memberCount: number;
}

type AuthedRequest = Request & { session: Session };

export function createApp(config: Config) {
  const app = express();
  const sealer = new Sealer(config.sessionSecret);
  const discord = new Discord(config);
  const bot = new Bot(config);
  const secure = config.publicUrl.startsWith("https://");
  const guildCache = new Map<string, { at: number; guilds: DiscordGuild[] }>();

  app.disable("x-powered-by");
  // 리버스 프록시(nginx 등) 한 단계 뒤에서 동작
  app.set("trust proxy", 1);
  app.use(express.json({ limit: "64kb" }));

  app.use((_req, res, next) => {
    res.setHeader("X-Content-Type-Options", "nosniff");
    res.setHeader("X-Frame-Options", "DENY");
    res.setHeader("Referrer-Policy", "same-origin");
    res.setHeader(
      "Content-Security-Policy",
      "default-src 'self'; img-src 'self' https://cdn.discordapp.com data:; style-src 'self' 'unsafe-inline'; " +
        "frame-ancestors 'none'; base-uri 'self'; form-action 'self'",
    );
    if (secure) res.setHeader("Strict-Transport-Security", "max-age=15552000");
    next();
  });

  // ------------------------------------------------------------------ 세션

  const readSession = (req: Request): Session | null => {
    const session = sealer.open<Session>(parseCookies(req.headers.cookie)[SESSION_COOKIE]);
    if (!session || typeof session.userId !== "string" || !SNOWFLAKE.test(session.userId)) return null;
    if (typeof session.expiresAt !== "number" || session.expiresAt <= Date.now()) return null;
    return session;
  };

  const clearSession = (res: Response) => {
    res.append("Set-Cookie", cookie(SESSION_COOKIE, "", { maxAgeSeconds: 0, secure }));
  };

  const requireSession = (req: Request, res: Response, next: NextFunction) => {
    const session = readSession(req);
    if (!session) {
      res.status(401).json({ error: "unauthenticated", message: "로그인이 필요해요.", problems: [] });
      return;
    }
    (req as AuthedRequest).session = session;
    next();
  };

  const requireCsrfHeader = (req: Request, res: Response, next: NextFunction) => {
    if (req.headers[CSRF_HEADER] !== "1") {
      res.status(403).json({ error: "forbidden", message: "허용되지 않은 요청이에요.", problems: [] });
      return;
    }
    next();
  };

  /** Discord 기준으로 이 사용자가 소유한 서버. Discord 토큰이 더는 안 통하면 null */
  const discordOwnedGuilds = async (session: Session): Promise<DiscordGuild[] | null> => {
    const cached = guildCache.get(session.userId);
    if (cached && Date.now() - cached.at < GUILD_CACHE_MS) return cached.guilds;
    try {
      const guilds = await discord.ownedGuilds(session.accessToken);
      guildCache.set(session.userId, { at: Date.now(), guilds });
      if (guildCache.size > 5000) guildCache.delete(guildCache.keys().next().value!);
      return guilds;
    } catch (error) {
      if (error instanceof DiscordError && error.status === 401) return null;
      throw error;
    }
  };

  // ------------------------------------------------------------------ 로그인

  app.get("/auth/login", (_req, res) => {
    const state = randomBytes(24).toString("base64url");
    res.append("Set-Cookie", cookie(STATE_COOKIE, state, { maxAgeSeconds: 600, secure }));
    res.redirect(discord.authorizeUrl(state));
  });

  app.get("/auth/callback", async (req, res) => {
    const expected = parseCookies(req.headers.cookie)[STATE_COOKIE] ?? "";
    res.append("Set-Cookie", cookie(STATE_COOKIE, "", { maxAgeSeconds: 0, secure }));

    const state = typeof req.query.state === "string" ? req.query.state : "";
    const code = typeof req.query.code === "string" ? req.query.code : "";
    if (typeof req.query.error === "string") {
      // Discord 화면에서 '취소'를 누른 경우
      res.redirect("/?login=cancelled");
      return;
    }
    if (!expected || !code || !sameText(state, expected)) {
      res.redirect("/?login=failed");
      return;
    }
    try {
      const token = await discord.exchangeCode(code);
      const user = await discord.user(token.accessToken);
      const maxAgeSeconds = Math.max(60, Math.min(token.expiresInSeconds, 7 * 24 * 3600));
      const session: Session = {
        userId: user.id,
        name: user.name,
        avatarUrl: user.avatarUrl,
        accessToken: token.accessToken,
        expiresAt: Date.now() + maxAgeSeconds * 1000,
      };
      res.append("Set-Cookie", cookie(SESSION_COOKIE, sealer.seal(session), { maxAgeSeconds, secure }));
      res.redirect("/servers");
    } catch (error) {
      console.error("로그인 실패:", error instanceof Error ? error.message : error);
      res.redirect("/?login=failed");
    }
  });

  app.post("/auth/logout", requireCsrfHeader, async (req, res) => {
    const session = readSession(req);
    if (session) {
      guildCache.delete(session.userId);
      await discord.revoke(session.accessToken);
    }
    clearSession(res);
    res.json({ ok: true });
  });

  // ------------------------------------------------------------------ API

  app.use("/api", (_req, res, next) => {
    res.setHeader("Cache-Control", "no-store");
    next();
  });

  /** 첫 화면에 필요한 정보. 로그인하지 않아도 볼 수 있음 */
  app.get("/api/session", async (req, res) => {
    const session = readSession(req);
    const meta = await bot.meta();
    res.json({
      user: session ? { id: session.userId, name: session.name, avatarUrl: session.avatarUrl } : null,
      bot: meta.status === 200 ? meta.body : null,
      supportUrl: config.supportUrl,
    });
  });

  /** 소유한 서버 목록. 봇이 있는 서버는 관리할 수 있고, 없는 서버는 초대 링크를 보여 준다. */
  app.get("/api/servers", requireSession, async (req, res) => {
    const { session } = req as AuthedRequest;
    const [owned, managed] = await Promise.all([discordOwnedGuilds(session), bot.ownedGuilds(session.userId)]);
    if (owned === null) {
      clearSession(res);
      res.status(401).json({ error: "unauthenticated", message: "로그인이 만료됐어요. 다시 로그인해 주세요.", problems: [] });
      return;
    }
    if (managed.status !== 200) {
      res.status(managed.status).json(managed.body);
      return;
    }
    const botGuilds = new Map((managed.body as OwnedBotGuild[]).map((guild) => [guild.id, guild]));
    const servers = [
      // 봇이 아는 서버가 기준. Discord 목록은 30초 늦을 수 있음
      ...[...botGuilds.values()].map((guild) => ({ ...guild, botPresent: true })),
      ...owned
        .filter((guild) => !botGuilds.has(guild.id))
        .map((guild) => ({ ...guild, memberCount: null, botPresent: false })),
    ];
    res.json({ servers });
  });

  app.get("/api/servers/:id", requireSession, async (req, res) => {
    const { session } = req as AuthedRequest;
    const id = String(req.params.id);
    if (!SNOWFLAKE.test(id)) {
      res.status(404).json({ error: "guild_not_found", message: "서버를 찾을 수 없어요.", problems: [] });
      return;
    }
    // 소유자인지는 봇이 직접 확인한다.
    const result = await bot.guild(id, session.userId);
    res.status(result.status).json(result.body);
  });

  app.put("/api/servers/:id/:setting", requireSession, requireCsrfHeader, async (req, res) => {
    const { session } = req as AuthedRequest;
    const id = String(req.params.id);
    const setting = String(req.params.setting);
    if (!SNOWFLAKE.test(id) || !SETTINGS.has(setting)) {
      res.status(404).json({ error: "not_found", message: "없는 주소예요.", problems: [] });
      return;
    }
    const result = await bot.updateSetting(id, setting, session.userId, req.body ?? {});
    res.status(result.status).json(result.body);
  });

  app.use("/api", (_req, res) => {
    res.status(404).json({ error: "not_found", message: "없는 주소예요.", problems: [] });
  });

  // ------------------------------------------------------------------ 화면

  /**
   * 주소를 직접 입력해 들어오는 경우의 확인.
   * 로그인하지 않았으면 첫 화면으로, 소유하지 않은 서버(또는 봇이 없는 서버)면 서버 목록으로 돌려보낸다.
   * 화면(src/)과 API도 같은 확인을 하므로 여기를 지나쳐도 설정은 보이지 않는다.
   */
  app.get(["/servers", "/servers/*rest"], async (req, res, next) => {
    const session = readSession(req);
    if (!session) {
      res.redirect("/");
      return;
    }
    const guildId = req.path.split("/")[2];
    if (guildId) {
      const managed = SNOWFLAKE.test(guildId) ? await bot.ownedGuilds(session.userId) : null;
      // 봇에 연결하지 못했을 때는 화면이 오류를 안내하도록 그대로 보낸다.
      const reachable = managed?.status === 200;
      const owns = reachable && (managed.body as OwnedBotGuild[]).some((guild) => guild.id === guildId);
      if (!managed || (reachable && !owns)) {
        res.redirect("/servers");
        return;
      }
    }
    next();
  });

  if (config.clientDir) {
    const clientDir = config.clientDir;
    app.use(express.static(clientDir, { index: false, maxAge: "1h" }));
    app.get("/{*rest}", (_req, res) => {
      res.setHeader("Cache-Control", "no-cache");
      res.sendFile(path.join(clientDir, "index.html"));
    });
  }

  app.use((error: unknown, _req: Request, res: Response, _next: NextFunction) => {
    const status = (error as { status?: number }).status;
    if (status && status >= 400 && status < 500) {
      // 잘못된 JSON, 너무 큰 본문 등
      res.status(status).json({ error: "bad_request", message: "요청 형식이 잘못됐어요.", problems: [] });
      return;
    }
    console.error("요청 처리 실패:", error);
    res.status(500).json({ error: "internal", message: "요청을 처리하지 못했어요.", problems: [] });
  });

  return app;
}

function sameText(a: string, b: string): boolean {
  const left = Buffer.from(a);
  const right = Buffer.from(b);
  return left.length === right.length && timingSafeEqual(left, right);
}
