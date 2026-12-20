import { useEffect, useState } from "react";
import { Link, useLocation } from "react-router-dom";
import { api, ApiError } from "../api";
import { useSession } from "../App";
import { GuildIcon, TopBar } from "../components/Chrome";
import type { ServerSummary } from "../types";

export function Servers() {
  const { session, expire } = useSession();
  const location = useLocation();
  const [servers, setServers] = useState<ServerSummary[] | null>(null);
  const [error, setError] = useState<ApiError | null>(null);
  const [attempt, setAttempt] = useState(0);
  // 관리 화면에서 돌려보내졌을 때의 안내
  const notice = (location.state as { notice?: string } | null)?.notice;

  useEffect(() => {
    let cancelled = false;
    setError(null);
    api
      .get<{ servers: ServerSummary[] }>("/api/servers")
      .then((result) => !cancelled && setServers(result.servers))
      .catch((caught: ApiError) => {
        if (cancelled) return;
        if (caught.status === 401) expire();
        else setError(caught);
      });
    return () => {
      cancelled = true;
    };
  }, [attempt, expire]);

  const managed = servers?.filter((server) => server.botPresent) ?? [];
  const others = servers?.filter((server) => !server.botPresent) ?? [];

  return (
    <>
      <TopBar />
      <main className="page narrow">
        <h1>관리할 서버를 고르세요</h1>
        <p className="page-lead">내가 소유한 서버만 보여요.</p>

        {notice && (
          <p className="notice" role="alert">
            {notice}
          </p>
        )}

        {error ? (
          <div className="notice error" role="alert">
            <p>{error.message}</p>
            <button className="button" onClick={() => setAttempt(attempt + 1)}>
              다시 시도
            </button>
          </div>
        ) : servers === null ? (
          <ul className="server-list" aria-busy="true">
            <li className="server-row skeleton" />
            <li className="server-row skeleton" />
          </ul>
        ) : servers.length === 0 ? (
          <div className="empty">
            <p>소유한 서버가 없어요.</p>
            <p>서버 설정은 소유자만 바꿀 수 있어요. 다른 계정으로 서버를 만들었다면 그 계정으로 로그인해 주세요.</p>
          </div>
        ) : (
          <>
            {managed.length > 0 && (
              <ul className="server-list">
                {managed.map((server) => (
                  <li key={server.id}>
                    <Link className="server-row" to={`/servers/${server.id}`}>
                      <GuildIcon name={server.name} iconUrl={server.iconUrl} />
                      <span className="server-name">{server.name}</span>
                      {server.memberCount !== null && (
                        <span className="server-meta">멤버 {server.memberCount.toLocaleString("ko-KR")}명</span>
                      )}
                      <span className="server-action">설정 열기</span>
                    </Link>
                  </li>
                ))}
              </ul>
            )}

            {others.length > 0 && (
              <>
                <h2 className="list-heading">MCBOT이 아직 없는 서버</h2>
                <ul className="server-list">
                  {others.map((server) => (
                    <li key={server.id} className="server-row muted">
                      <GuildIcon name={server.name} iconUrl={server.iconUrl} />
                      <span className="server-name">{server.name}</span>
                      {session.bot && (
                        <a
                          className="button"
                          href={`${session.bot.inviteUrl}&guild_id=${server.id}&disable_guild_select=true`}
                          target="_blank"
                          rel="noreferrer"
                        >
                          봇 추가
                        </a>
                      )}
                    </li>
                  ))}
                </ul>
                <p className="hint">봇을 추가한 뒤 이 화면을 새로 고치면 설정을 열 수 있어요. 목록 반영에 30초쯤 걸릴 수 있어요.</p>
              </>
            )}
          </>
        )}
      </main>
    </>
  );
}
