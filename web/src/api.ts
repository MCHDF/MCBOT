import type { ApiErrorBody } from "./types";

export class ApiError extends Error {
  constructor(
    public readonly status: number,
    public readonly code: string,
    message: string,
    public readonly problems: string[],
  ) {
    super(message);
  }
}

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  let response: Response;
  try {
    response = await fetch(path, {
      method,
      credentials: "same-origin",
      headers: {
        ...(body === undefined ? {} : { "Content-Type": "application/json" }),
        // 설정을 바꾸는 요청에 서버가 요구하는 헤더 (다른 사이트는 붙일 수 없음)
        ...(method === "GET" ? {} : { "X-MCBOT-Request": "1" }),
      },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch {
    throw new ApiError(0, "network", "서버에 연결하지 못했어요. 인터넷 연결을 확인해 주세요.", []);
  }
  let json: unknown = null;
  try {
    json = await response.json();
  } catch {
    // 본문이 JSON이 아니면 아래에서 일반 오류로 처리
  }
  if (!response.ok) {
    const error = (json ?? {}) as Partial<ApiErrorBody>;
    throw new ApiError(
      response.status,
      error.error ?? "unknown",
      error.message ?? "요청을 처리하지 못했어요.",
      error.problems ?? [],
    );
  }
  return json as T;
}

export const api = {
  get: <T>(path: string) => request<T>("GET", path),
  put: <T>(path: string, body: unknown) => request<T>("PUT", path, body),
  post: <T>(path: string) => request<T>("POST", path),
};
