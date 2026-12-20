/** 봇 API와 웹 서버가 내려 주는 데이터의 모양. ID는 모두 문자열 (JavaScript 숫자 범위를 넘음) */

export interface User {
  id: string;
  name: string;
  avatarUrl: string | null;
}

export interface BotMeta {
  name: string;
  avatarUrl: string;
  inviteUrl: string;
  guildCount: number;
}

export interface SessionInfo {
  user: User | null;
  /** 봇에 연결하지 못하면 null */
  bot: BotMeta | null;
  supportUrl: string | null;
}

export interface ServerSummary {
  id: string;
  name: string;
  iconUrl: string | null;
  memberCount: number | null;
  botPresent: boolean;
}

export type ChannelType = "TEXT" | "VOICE" | "CATEGORY" | "NEWS" | "STAGE" | "FORUM" | "MEDIA" | string;

export interface Channel {
  id: string;
  name: string;
  type: ChannelType;
  parentId: string | null;
  /** 봇에게 없는 권한 (Permission 이름) */
  missingPermissions: string[];
}

export interface LogCategorySettings {
  enabled: boolean;
  /** null이면 기본 로그 채널 */
  channelId: string | null;
  events: string[];
  excludedChannels: string[];
  ignoreBots: boolean;
}

export interface LogSettings {
  defaultChannelId: string | null;
  categories: Record<string, LogCategorySettings>;
}

export interface CountChannelSettings {
  channelId: string | null;
  title: string;
  defaultTitle: string;
  memberCount: number;
}

export interface Settings {
  log: LogSettings;
  countChannel: CountChannelSettings;
  infoOthers: boolean;
}

export interface LogCategoryDef {
  key: string;
  label: string;
  color: string;
  botsToggleable: boolean;
  botsTitle: string;
  botsHint: string;
  exclusionChannelTypes: string[];
  requiredPermissions: { key: string; label: string }[];
  events: { key: string; label: string; description: string }[];
}

export interface GuildOverview {
  id: string;
  name: string;
  iconUrl: string | null;
  memberCount: number;
  onlineCount: number | null;
  textChannelCount: number;
  voiceChannelCount: number;
  roleCount: number;
  boostCount: number;
  boostTier: number;
  createdAt: string;
  botJoinedAt: string;
}

export interface GuildDetail {
  guild: GuildOverview;
  channels: Channel[];
  settings: Settings;
  logCategories: LogCategoryDef[];
}

export interface ApiErrorBody {
  error: string;
  message: string;
  problems: string[];
}
