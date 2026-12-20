import { useEffect, useState } from "react";
import { api, ApiError } from "./api";
import type { SaveState } from "./components/SaveBar";
import type { Settings } from "./types";

/**
 * 설정 한 묶음의 편집 상태. 저장된 값(saved)에서 시작한 초안(draft)을 고치고, 저장하면 봇이 돌려준 설정으로 맞춘다.
 *
 * @param path   저장할 주소
 * @param saved  봇에 저장돼 있는 값
 * @param toBody 초안을 요청 본문으로 바꾸는 함수
 */
export function useSettingForm<T>(options: {
  path: string;
  saved: T;
  toBody?: (draft: T) => unknown;
  onSaved: (settings: Settings) => void;
  onUnauthorized: (error: ApiError) => void;
}) {
  const { saved } = options;
  const [draft, setDraft] = useState<T>(saved);
  const [state, setState] = useState<SaveState>({ kind: "idle" });
  const savedKey = JSON.stringify(saved);

  // 저장된 값이 바뀌면(저장 직후 등) 초안을 거기에 맞춘다.
  useEffect(() => {
    setDraft(JSON.parse(savedKey) as T);
  }, [savedKey]);

  const dirty = JSON.stringify(draft) !== savedKey;

  // 저장하지 않고 창을 닫으려 하면 브라우저가 한 번 묻는다.
  useEffect(() => {
    if (!dirty) return;
    const warn = (event: BeforeUnloadEvent) => event.preventDefault();
    window.addEventListener("beforeunload", warn);
    return () => window.removeEventListener("beforeunload", warn);
  }, [dirty]);

  const update = (next: T) => {
    setDraft(next);
    if (state.kind !== "saving") setState({ kind: "idle" });
  };

  const save = async () => {
    setState({ kind: "saving" });
    try {
      const settings = await api.put<Settings>(options.path, options.toBody ? options.toBody(draft) : draft);
      options.onSaved(settings);
      setState({ kind: "saved" });
    } catch (error) {
      const apiError = error instanceof ApiError ? error : new ApiError(0, "unknown", "저장하지 못했어요.", []);
      if (apiError.status === 401 || apiError.status === 403 || apiError.status === 404) {
        options.onUnauthorized(apiError);
        return;
      }
      setState({ kind: "error", error: apiError });
    }
  };

  const reset = () => {
    setDraft(JSON.parse(savedKey) as T);
    setState({ kind: "idle" });
  };

  return { draft, update, dirty, state, save, reset };
}
