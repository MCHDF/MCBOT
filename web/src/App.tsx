import { createContext, useCallback, useContext, useEffect, useState } from "react";
import { Navigate, Route, Routes } from "react-router-dom";
import { api } from "./api";
import { Guild } from "./pages/Guild";
import { Landing } from "./pages/Landing";
import { Servers } from "./pages/Servers";
import type { SessionInfo } from "./types";

interface SessionContextValue {
  session: SessionInfo;
  /** 로그인이 풀린 것을 알게 됐을 때 (API가 401을 돌려줌) */
  expire: () => void;
  logout: () => Promise<void>;
}

const SessionContext = createContext<SessionContextValue | null>(null);

export function useSession(): SessionContextValue {
  const value = useContext(SessionContext);
  if (!value) throw new Error("SessionContext 밖에서 사용됨");
  return value;
}

export function App() {
  const [session, setSession] = useState<SessionInfo | null>(null);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    api
      .get<SessionInfo>("/api/session")
      .then(setSession)
      .catch(() => setFailed(true));
  }, []);

  const expire = useCallback(() => setSession((current) => current && { ...current, user: null }), []);
  const logout = useCallback(async () => {
    try {
      await api.post("/auth/logout");
    } finally {
      expire();
    }
  }, [expire]);

  if (failed) {
    return (
      <main className="blank">
        <h1>홈페이지에 연결하지 못했어요</h1>
        <p>잠시 후 새로 고쳐 주세요.</p>
        <button className="button" onClick={() => window.location.reload()}>
          새로 고침
        </button>
      </main>
    );
  }
  if (!session) {
    return <main className="blank" aria-busy="true" />;
  }

  // 로그인하지 않은 채 관리 화면 주소로 들어오면 첫 화면으로 보낸다. (서버도 같은 확인을 한다)
  const guarded = (page: React.ReactNode) => (session.user ? page : <Navigate to="/" replace />);

  return (
    <SessionContext.Provider value={{ session, expire, logout }}>
      <Routes>
        <Route path="/" element={<Landing />} />
        <Route path="/servers" element={guarded(<Servers />)} />
        <Route path="/servers/:guildId/*" element={guarded(<Guild />)} />
        <Route path="*" element={<Navigate to={session.user ? "/servers" : "/"} replace />} />
      </Routes>
    </SessionContext.Provider>
  );
}
