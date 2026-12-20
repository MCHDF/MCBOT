import type { Config } from "./config.js";

/** 봇 내부 API의 응답. 본문은 그대로 브라우저에 넘긴다. */
export interface BotResponse {
  status: number;
  body: unknown;
}

/**
 * 봇(Java)의 내부 API 호출.
 * 설정은 모두 봇이 저장한다. 봇이 메모리에 든 설정을 주기적으로 DB에 덮어쓰기 때문에,
 * 웹 서버가 DB를 직접 고치면 값이 되돌아간다.
 */
export class Bot {
  constructor(private readonly config: Config) {}

  meta(): Promise<BotResponse> {
    return this.request("GET", "/api/meta");
  }

  ownedGuilds(userId: string): Promise<BotResponse> {
    return this.request("GET", `/api/users/${userId}/guilds`);
  }

  guild(guildId: string, userId: string): Promise<BotResponse> {
    return this.request("GET", `/api/guilds/${guildId}`, userId);
  }

  updateSetting(guildId: string, setting: string, userId: string, body: unknown): Promise<BotResponse> {
    return this.request("PUT", `/api/guilds/${guildId}/${setting}`, userId, body);
  }

  private async request(method: string, path: string, userId?: string, body?: unknown): Promise<BotResponse> {
    const headers: Record<string, string> = { Authorization: `Bearer ${this.config.botApiToken}` };
    if (userId) headers["X-User-Id"] = userId;
    if (body !== undefined) headers["Content-Type"] = "application/json";
    try {
      const response = await fetch(`${this.config.botApiUrl}${path}`, {
        method,
        headers,
        body: body === undefined ? undefined : JSON.stringify(body),
        signal: AbortSignal.timeout(10_000),
      });
      if (response.status === 401) {
        // 토큰이 안 맞는 건 설정 문제이므로 사용자에게는 봇 연결 오류로 보여 준다.
        console.error("봇 API가 토큰을 거부했습니다. BOT_API_TOKEN 과 봇의 DASHBOARD_API_TOKEN 을 확인하세요.");
        return unavailable();
      }
      return { status: response.status, body: await response.json() };
    } catch (error) {
      console.error(`봇 API 호출 실패 (${method} ${path}):`, error instanceof Error ? error.message : error);
      return unavailable();
    }
  }
}

function unavailable(): BotResponse {
  return {
    status: 502,
    body: { error: "bot_unavailable", message: "봇에 연결하지 못했어요. 잠시 후 다시 시도해 주세요.", problems: [] },
  };
}
