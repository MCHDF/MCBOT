/**
 * Discord 앱이나 봇 없이 화면을 띄워 보는 개발용 서버.
 *   npm run dev:mock  →  http://localhost:5173
 * 가짜 Discord(8091)와 가짜 봇 API(8090)를 띄우고, 진짜 웹 서버(8080)를 거기에 연결한다.
 * '로그인'을 누르면 묻지 않고 가짜 사용자로 로그인된다.
 */
import express from "express";
import { createApp } from "../server/app.js";
import type { Channel, GuildDetail, LogCategoryDef, Settings } from "../src/types.js";

const USER = { id: "100000000000000001", username: "mchdf", global_name: "MCHDF", avatar: null };
const BOT_TOKEN = "mock-bot-token-mock-bot-token-mock";
const WEB = "http://localhost:5173";

const logCategories: LogCategoryDef[] = [
  {
    key: "message", label: "메시지", color: "#F0B232", botsToggleable: false,
    botsTitle: "봇 메시지 무시", botsHint: "봇 메시지는 저장하지 않아서 항상 기록되지 않아요",
    exclusionChannelTypes: ["TEXT", "NEWS", "FORUM", "MEDIA", "VOICE", "STAGE"],
    requiredPermissions: [
      { key: "VIEW_CHANNEL", label: "채널 보기" }, { key: "MESSAGE_SEND", label: "메시지 보내기" },
      { key: "MESSAGE_EMBED_LINKS", label: "링크 첨부" }, { key: "MESSAGE_ATTACH_FILES", label: "파일 첨부" },
    ],
    events: [
      { key: "message_delete", label: "메시지 삭제", description: "내용 · 작성자" },
      { key: "message_update", label: "메시지 수정", description: "수정 전후 비교" },
      { key: "message_bulk_delete", label: "대량 삭제", description: "삭제된 개수 · 전체 내용" },
    ],
  },
  {
    key: "member", label: "멤버 입장·퇴장", color: "#23A55A", botsToggleable: true,
    botsTitle: "봇 무시", botsHint: "봇 계정의 입장·퇴장은 기록하지 않아요",
    exclusionChannelTypes: [],
    requiredPermissions: [
      { key: "VIEW_CHANNEL", label: "채널 보기" }, { key: "MESSAGE_SEND", label: "메시지 보내기" },
      { key: "MESSAGE_EMBED_LINKS", label: "링크 첨부" },
    ],
    events: [
      { key: "member_join", label: "멤버 입장", description: "몇 번째 멤버 · 계정 생성일" },
      { key: "member_leave", label: "멤버 퇴장", description: "서버 가입일" },
    ],
  },
  {
    key: "voice", label: "음성 채널", color: "#5865F2", botsToggleable: true,
    botsTitle: "봇 무시", botsHint: "음악 봇 같은 봇의 음성 채널 활동은 기록하지 않아요",
    exclusionChannelTypes: ["VOICE", "STAGE"],
    requiredPermissions: [
      { key: "VIEW_CHANNEL", label: "채널 보기" }, { key: "MESSAGE_SEND", label: "메시지 보내기" },
      { key: "MESSAGE_EMBED_LINKS", label: "링크 첨부" },
    ],
    events: [
      { key: "voice_join", label: "음성 채널 입장", description: "들어간 채널" },
      { key: "voice_leave", label: "음성 채널 퇴장", description: "나간 채널" },
      { key: "voice_move", label: "채널 이동", description: "이전 채널 → 이후 채널" },
    ],
  },
];

const channel = (id: string, name: string, type: string, parentId: string | null, missing: string[] = []): Channel =>
  ({ id, name, type, parentId, missingPermissions: missing });

const channels: Channel[] = [
  channel("201", "공지", "CATEGORY", null),
  channel("211", "공지사항", "NEWS", "201"),
  channel("212", "규칙", "TEXT", "201"),
  channel("202", "커뮤니티", "CATEGORY", null),
  channel("221", "잡담", "TEXT", "202"),
  channel("222", "게임-모집", "TEXT", "202"),
  channel("223", "질문", "FORUM", "202"),
  channel("203", "운영", "CATEGORY", null),
  channel("231", "서버-로그", "TEXT", "203"),
  channel("232", "메시지-로그", "TEXT", "203"),
  channel("233", "운영진-전용", "TEXT", "203", ["VIEW_CHANNEL", "MESSAGE_SEND"]),
  channel("204", "음성", "CATEGORY", null),
  channel("241", "멤버 수 : 1284", "VOICE", "204"),
  channel("242", "수다방", "VOICE", "204"),
  channel("243", "게임방", "VOICE", "204", ["MANAGE_CHANNEL"]),
  channel("244", "무대", "STAGE", "204"),
];

const settings: Settings = {
  log: {
    defaultChannelId: "231",
    categories: {
      message: { enabled: true, channelId: "232", events: ["message_delete", "message_update", "message_bulk_delete"], excludedChannels: ["233"], ignoreBots: true },
      member: { enabled: true, channelId: null, events: ["member_join", "member_leave"], excludedChannels: [], ignoreBots: true },
      voice: { enabled: false, channelId: null, events: ["voice_join", "voice_leave", "voice_move"], excludedChannels: [], ignoreBots: false },
    },
  },
  countChannel: { channelId: "241", title: "멤버 수 :", defaultTitle: "멤버 수 :", memberCount: 1284 },
  infoOthers: true,
};

const GUILD_ID = "300000000000000001";
const detail = (): GuildDetail => ({
  guild: {
    id: GUILD_ID, name: "카운터온라인", iconUrl: null, memberCount: 1284, onlineCount: 312,
    textChannelCount: 8, voiceChannelCount: 4, roleCount: 17, boostCount: 9, boostTier: 2,
    createdAt: "2019-03-14T09:00:00Z", botJoinedAt: "2021-08-02T12:30:00Z",
  },
  channels, settings, logCategories,
});

// ------------------------------------------------------------------ 가짜 봇 API

const bot = express();
bot.use(express.json());
bot.use((req, res, next) => {
  if (req.headers.authorization !== `Bearer ${BOT_TOKEN}`) {
    res.status(401).json({ error: "unauthorized", message: "", problems: [] });
    return;
  }
  setTimeout(next, 250); // 실제와 비슷한 지연
});
bot.get("/api/meta", (_req, res) => {
  res.json({ name: "MCBOT", avatarUrl: "", inviteUrl: "https://discord.com/oauth2/authorize?client_id=0&scope=bot", guildCount: 42 });
});
bot.get("/api/users/:id/guilds", (req, res) => {
  res.json(req.params.id === USER.id ? [{ id: GUILD_ID, name: "카운터온라인", iconUrl: null, memberCount: 1284 }] : []);
});
bot.use("/api/guilds/:id", (req, res, next) => {
  if (req.params.id !== GUILD_ID) {
    res.status(404).json({ error: "guild_not_found", message: "봇이 이 서버에 없어요.", problems: [] });
    return;
  }
  next();
});
bot.get("/api/guilds/:id", (_req, res) => res.json(detail()));
bot.put("/api/guilds/:id/log", (req, res) => {
  const next = req.body as Settings["log"];
  const problems: string[] = [];
  for (const def of logCategories) {
    const category = next.categories[def.key];
    if (!category?.enabled) continue;
    const target = channels.find((c) => c.id === (category.channelId ?? next.defaultChannelId));
    if (category.events.length === 0) problems.push(`${def.label}: 기록할 이벤트를 하나 이상 골라 주세요.`);
    if (!target) problems.push(`${def.label}: 기록할 채널이 없어요. 기본 로그 채널을 고르거나 이 카테고리의 채널을 지정해 주세요.`);
    else if (target.missingPermissions.length > 0) problems.push(`${def.label}: 봇에게 #${target.name} 채널의 채널 보기, 메시지 보내기 권한이 없어요.`);
  }
  if (problems.length > 0) {
    res.status(422).json({ error: "invalid_settings", message: "설정을 저장할 수 없어요.", problems });
    return;
  }
  settings.log = next;
  res.json(settings);
});
bot.put("/api/guilds/:id/count-channel", (req, res) => {
  const { channelId, title } = req.body as { channelId: string | null; title?: string };
  const target = channels.find((c) => c.id === channelId);
  if (target && target.missingPermissions.length > 0) {
    res.status(422).json({ error: "invalid_settings", message: "설정을 저장할 수 없어요.", problems: [`봇에게 ${target.name} 채널의 채널 관리하기 권한이 없어서 채널 이름을 바꿀 수 없어요.`] });
    return;
  }
  settings.countChannel = { ...settings.countChannel, channelId, title: title?.trim() || "멤버 수 :" };
  res.json(settings);
});
bot.put("/api/guilds/:id/info-others", (req, res) => {
  settings.infoOthers = Boolean((req.body as { allowed: boolean }).allowed);
  res.json(settings);
});
bot.listen(8090);

// ------------------------------------------------------------------ 가짜 Discord

const discord = express();
discord.use(express.urlencoded({ extended: false }));
discord.get("/authorize", (req, res) => {
  res.redirect(`${req.query.redirect_uri}?code=mock-code&state=${encodeURIComponent(String(req.query.state))}`);
});
discord.post("/oauth2/token", (_req, res) => res.json({ access_token: "mock-access", expires_in: 604800, scope: "identify guilds" }));
discord.post("/oauth2/token/revoke", (_req, res) => res.json({}));
discord.get("/users/@me", (_req, res) => res.json(USER));
discord.get("/users/@me/guilds", (_req, res) =>
  res.json([
    { id: GUILD_ID, name: "카운터온라인", icon: null, owner: true },
    { id: "300000000000000002", name: "친구들 서버", icon: null, owner: true },
    { id: "300000000000000003", name: "남의 서버", icon: null, owner: false },
  ]),
);
discord.listen(8091);

// ------------------------------------------------------------------ 진짜 웹 서버

createApp({
  port: 8080,
  publicUrl: WEB,
  discordClientId: "0",
  discordClientSecret: "mock",
  discordApiUrl: "http://localhost:8091",
  discordAuthorizeUrl: "http://localhost:8091/authorize",
  sessionSecret: "mock-session-secret-mock-session-secret",
  botApiUrl: "http://localhost:8090",
  botApiToken: BOT_TOKEN,
  supportUrl: "https://discord.gg/example",
  clientDir: null,
}).listen(8080, () => console.log(`가짜 Discord · 가짜 봇으로 실행 중 → ${WEB}`));
