import { useCallback, useEffect, useState } from "react";
import { Link, Navigate, NavLink, Route, Routes, useNavigate, useParams } from "react-router-dom";
import { api, ApiError } from "../api";
import { useSession } from "../App";
import { GuildIcon, TopBar } from "../components/Chrome";
import type { GuildDetail, Settings } from "../types";
import { CountChannelSection } from "./sections/CountChannelSection";
import { InfoSection } from "./sections/InfoSection";
import { LogSection } from "./sections/LogSection";
import { Overview } from "./sections/Overview";

export interface SectionProps {
  detail: GuildDetail;
  onSaved: (settings: Settings) => void;
  /** 저장하려는데 로그인이 풀렸거나 더는 소유자가 아닐 때 */
  onUnauthorized: (error: ApiError) => void;
}

export function Guild() {
  const { guildId = "" } = useParams();
  const { expire } = useSession();
  const navigate = useNavigate();
  const [detail, setDetail] = useState<GuildDetail | null>(null);
  const [error, setError] = useState<ApiError | null>(null);
  const [attempt, setAttempt] = useState(0);

  // 주소를 직접 입력해 들어온 경우를 포함해, 볼 수 없는 서버면 목록으로 돌려보낸다.
  const turnAway = useCallback(
    (caught: ApiError) => {
      if (caught.status === 401) {
        expire();
        return;
      }
      navigate("/servers", {
        replace: true,
        state: {
          notice:
            caught.status === 403
              ? "서버 소유자만 설정을 볼 수 있어요."
              : "MCBOT이 없는 서버이거나 찾을 수 없는 서버예요.",
        },
      });
    },
    [expire, navigate],
  );

  useEffect(() => {
    let cancelled = false;
    setDetail(null);
    setError(null);
    api
      .get<GuildDetail>(`/api/servers/${guildId}`)
      .then((result) => !cancelled && setDetail(result))
      .catch((caught: ApiError) => {
        if (cancelled) return;
        if (caught.status === 401 || caught.status === 403 || caught.status === 404) turnAway(caught);
        else setError(caught);
      });
    return () => {
      cancelled = true;
    };
  }, [guildId, attempt, turnAway]);

  const onSaved = useCallback(
    (settings: Settings) => setDetail((current) => current && { ...current, settings }),
    [],
  );

  if (error) {
    return (
      <>
        <TopBar />
        <main className="page narrow">
          <div className="notice error" role="alert">
            <p>{error.message}</p>
            <button className="button" onClick={() => setAttempt(attempt + 1)}>
              다시 시도
            </button>
          </div>
        </main>
      </>
    );
  }

  const base = `/servers/${guildId}`;
  const section: SectionProps | null = detail && { detail, onSaved, onUnauthorized: turnAway };

  return (
    <>
      <TopBar>
        {detail && (
          <Link to="/servers" className="topbar-guild" title="다른 서버 고르기">
            <GuildIcon name={detail.guild.name} iconUrl={detail.guild.iconUrl} size={26} />
            <span>{detail.guild.name}</span>
            <span className="topbar-switch">서버 바꾸기</span>
          </Link>
        )}
      </TopBar>
      <div className="guild-layout">
        <nav className="guild-nav" aria-label="설정 메뉴">
          {/* 상대 주소는 지금 열린 메뉴 아래로 붙으므로 항상 전체 주소를 쓴다. */}
          <NavLink to={base} end>
            개요
          </NavLink>
          <NavLink to={`${base}/log`}>로그</NavLink>
          <NavLink to={`${base}/count-channel`}>멤버 수 채널</NavLink>
          <NavLink to={`${base}/info`}>/info 공개 범위</NavLink>
        </nav>
        <main className="guild-main">
          {section === null ? (
            <div className="loading" aria-busy="true">
              서버 정보를 불러오는 중…
            </div>
          ) : (
            <Routes>
              <Route index element={<Overview {...section} />} />
              <Route path="log" element={<LogSection {...section} />} />
              <Route path="count-channel" element={<CountChannelSection {...section} />} />
              <Route path="info" element={<InfoSection {...section} />} />
              <Route path="*" element={<Navigate to={base} replace />} />
            </Routes>
          )}
        </main>
      </div>
    </>
  );
}
