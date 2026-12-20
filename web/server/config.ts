export interface Config {
  port: number;
  /** 사용자가 접속하는 주소 (끝에 / 없음) */
  publicUrl: string;
  discordClientId: string;
  discordClientSecret: string;
  /** Discord API 주소. 테스트와 dev/mock.ts 에서만 바꿈 */
  discordApiUrl: string;
  /** Discord 로그인 화면 주소. 테스트와 dev/mock.ts 에서만 바꿈 */
  discordAuthorizeUrl: string;
  sessionSecret: string;
  botApiUrl: string;
  botApiToken: string;
  supportUrl: string | null;
  /** 빌드된 화면 파일 위치. null이면 화면을 서빙하지 않음 (개발 중에는 Vite가 맡음) */
  clientDir: string | null;
}

export function loadConfig(env: NodeJS.ProcessEnv, clientDir: string | null): Config {
  const missing: string[] = [];
  const required = (name: string): string => {
    const value = env[name]?.trim();
    if (!value) missing.push(name);
    return value ?? "";
  };

  const config: Config = {
    port: Number(env.PORT ?? 8080),
    publicUrl: required("PUBLIC_URL").replace(/\/+$/, ""),
    discordClientId: required("DISCORD_CLIENT_ID"),
    discordClientSecret: required("DISCORD_CLIENT_SECRET"),
    discordApiUrl: (env.DISCORD_API_URL?.trim() || "https://discord.com/api/v10").replace(/\/+$/, ""),
    discordAuthorizeUrl: env.DISCORD_AUTHORIZE_URL?.trim() || "https://discord.com/oauth2/authorize",
    sessionSecret: required("SESSION_SECRET"),
    botApiUrl: required("BOT_API_URL").replace(/\/+$/, ""),
    botApiToken: required("BOT_API_TOKEN"),
    supportUrl: env.SUPPORT_URL?.trim() || null,
    clientDir,
  };

  if (missing.length > 0) {
    throw new Error(`.env 에 다음 값이 필요합니다: ${missing.join(", ")} (web/.env.example 참고)`);
  }
  if (config.sessionSecret.length < 32) {
    throw new Error("SESSION_SECRET 은 32자 이상이어야 합니다. (openssl rand -hex 32)");
  }
  if (!Number.isInteger(config.port) || config.port < 0 || config.port > 65535) {
    throw new Error("PORT 가 올바른 포트 번호가 아닙니다.");
  }
  if (!/^https?:\/\//.test(config.publicUrl)) {
    throw new Error("PUBLIC_URL 은 http:// 또는 https:// 로 시작해야 합니다.");
  }
  return config;
}
