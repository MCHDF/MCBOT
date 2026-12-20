import { createCipheriv, createDecipheriv, createHash, randomBytes } from "node:crypto";

/** 로그인 쿠키에 담는 내용. 서버에 세션 저장소를 두지 않고 암호화한 쿠키 하나로 끝낸다. */
export interface Session {
  userId: string;
  name: string;
  avatarUrl: string | null;
  /** Discord 액세스 토큰. 소유한 서버 목록을 다시 읽을 때 씀 */
  accessToken: string;
  /** 만료 시각 (ms) */
  expiresAt: number;
}

/**
 * 값을 AES-256-GCM으로 암호화해 쿠키에 넣을 수 있는 문자열로 만든다.
 * 암호화와 변조 확인이 함께 되므로, 열리는 쿠키는 이 서버가 만든 것이다.
 */
export class Sealer {
  private readonly key: Buffer;

  constructor(secret: string) {
    this.key = createHash("sha256").update(secret).digest();
  }

  seal(value: unknown): string {
    const iv = randomBytes(12);
    const cipher = createCipheriv("aes-256-gcm", this.key, iv);
    const body = Buffer.concat([cipher.update(JSON.stringify(value), "utf8"), cipher.final()]);
    return Buffer.concat([iv, cipher.getAuthTag(), body]).toString("base64url");
  }

  /** 열 수 없으면(변조, 다른 키, 깨진 값) null */
  open<T>(sealed: string | undefined): T | null {
    if (!sealed) return null;
    try {
      const raw = Buffer.from(sealed, "base64url");
      if (raw.length < 29) return null;
      const decipher = createDecipheriv("aes-256-gcm", this.key, raw.subarray(0, 12));
      decipher.setAuthTag(raw.subarray(12, 28));
      const body = Buffer.concat([decipher.update(raw.subarray(28)), decipher.final()]);
      return JSON.parse(body.toString("utf8")) as T;
    } catch {
      return null;
    }
  }
}

export function parseCookies(header: string | undefined): Record<string, string> {
  const cookies: Record<string, string> = {};
  for (const part of (header ?? "").split(";")) {
    const index = part.indexOf("=");
    if (index < 0) continue;
    const name = part.slice(0, index).trim();
    if (name) cookies[name] = part.slice(index + 1).trim();
  }
  return cookies;
}

export function cookie(name: string, value: string, options: { maxAgeSeconds: number; secure: boolean }): string {
  const parts = [`${name}=${value}`, "Path=/", "HttpOnly", "SameSite=Lax", `Max-Age=${options.maxAgeSeconds}`];
  if (options.secure) parts.push("Secure");
  return parts.join("; ");
}
