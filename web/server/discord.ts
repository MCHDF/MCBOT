import type { Config } from "./config.js";

export interface DiscordUser {
  id: string;
  name: string;
  avatarUrl: string | null;
}

export interface DiscordGuild {
  id: string;
  name: string;
  iconUrl: string | null;
}

export interface Token {
  accessToken: string;
  expiresInSeconds: number;
}

export class DiscordError extends Error {
  constructor(public readonly status: number, message: string) {
    super(message);
  }
}

/** 로그인에 쓰는 Discord OAuth2 호출. scope: identify(누구인지), guilds(어느 서버의 소유자인지) */
export class Discord {
  static readonly SCOPE = "identify guilds";

  constructor(private readonly config: Config) {}

  get redirectUri(): string {
    return `${this.config.publicUrl}/auth/callback`;
  }

  authorizeUrl(state: string): string {
    const url = new URL(this.config.discordAuthorizeUrl);
    url.searchParams.set("client_id", this.config.discordClientId);
    url.searchParams.set("response_type", "code");
    url.searchParams.set("redirect_uri", this.redirectUri);
    url.searchParams.set("scope", Discord.SCOPE);
    url.searchParams.set("state", state);
    url.searchParams.set("prompt", "none");
    return url.toString();
  }

  async exchangeCode(code: string): Promise<Token> {
    const response = await fetch(`${this.config.discordApiUrl}/oauth2/token`, {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body: new URLSearchParams({
        grant_type: "authorization_code",
        code,
        redirect_uri: this.redirectUri,
        client_id: this.config.discordClientId,
        client_secret: this.config.discordClientSecret,
      }),
      signal: AbortSignal.timeout(10_000),
    });
    if (!response.ok) {
      throw new DiscordError(response.status, "Discord 로그인 코드를 확인하지 못했어요.");
    }
    const json = (await response.json()) as { access_token: string; expires_in: number; scope?: string };
    const scopes = (json.scope ?? "").split(" ");
    if (!scopes.includes("identify") || !scopes.includes("guilds")) {
      throw new DiscordError(403, "필요한 권한(identify, guilds)을 허용하지 않았어요.");
    }
    return { accessToken: json.access_token, expiresInSeconds: json.expires_in };
  }

  async user(accessToken: string): Promise<DiscordUser> {
    const json = await this.get<{ id: string; username: string; global_name?: string | null; avatar?: string | null }>(
      "/users/@me",
      accessToken,
    );
    return {
      id: json.id,
      name: json.global_name || json.username,
      avatarUrl: json.avatar ? `https://cdn.discordapp.com/avatars/${json.id}/${json.avatar}.png?size=64` : null,
    };
  }

  /** 이 사용자가 소유한 서버 (봇이 없는 서버 포함) */
  async ownedGuilds(accessToken: string): Promise<DiscordGuild[]> {
    const guilds = await this.get<{ id: string; name: string; icon?: string | null; owner?: boolean }[]>(
      "/users/@me/guilds",
      accessToken,
    );
    return guilds
      .filter((guild) => guild.owner === true)
      .map((guild) => ({
        id: guild.id,
        name: guild.name,
        iconUrl: guild.icon ? `https://cdn.discordapp.com/icons/${guild.id}/${guild.icon}.png?size=96` : null,
      }));
  }

  /** 로그아웃할 때 토큰을 없앤다. 실패해도 쿠키는 지우므로 조용히 넘어간다. */
  async revoke(accessToken: string): Promise<void> {
    try {
      await fetch(`${this.config.discordApiUrl}/oauth2/token/revoke`, {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: new URLSearchParams({
          token: accessToken,
          client_id: this.config.discordClientId,
          client_secret: this.config.discordClientSecret,
        }),
        signal: AbortSignal.timeout(5_000),
      });
    } catch {
      // 무시
    }
  }

  private async get<T>(path: string, accessToken: string): Promise<T> {
    const response = await fetch(`${this.config.discordApiUrl}${path}`, {
      headers: { Authorization: `Bearer ${accessToken}` },
      signal: AbortSignal.timeout(10_000),
    });
    if (!response.ok) {
      throw new DiscordError(response.status, "Discord에서 정보를 가져오지 못했어요.");
    }
    return (await response.json()) as T;
  }
}
