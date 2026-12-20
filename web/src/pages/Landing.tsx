import { useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { useSession } from "../App";
import { Switch } from "../components/Chrome";

const DEMO = [
  {
    key: "message",
    label: "메시지",
    color: "#F0B232",
    entries: [
      { title: "메시지 삭제", who: "민트초코", detail: "#잡담 · “오늘 저녁 8시에 점검 있어요”" },
      { title: "메시지 수정", who: "새벽감성", detail: "#게임-모집 · “4인 팟” → “5인 팟”" },
    ],
  },
  {
    key: "member",
    label: "멤버 입장·퇴장",
    color: "#23A55A",
    entries: [{ title: "멤버 입장", who: "고양이발바닥", detail: "1,285번째 멤버 · 계정 생성 3년 전" }],
  },
  {
    key: "voice",
    label: "음성 채널",
    color: "#5865F2",
    entries: [{ title: "채널 이동", who: "도토리", detail: "수다방 → 게임방" }],
  },
];

const NOTICES: Record<string, string> = {
  failed: "로그인하지 못했어요. 다시 시도해 주세요.",
  cancelled: "로그인을 취소했어요.",
};

export function Landing() {
  const { session } = useSession();
  const [params] = useSearchParams();
  const [enabled, setEnabled] = useState<Record<string, boolean>>({ message: true, member: true, voice: false });
  const notice = NOTICES[params.get("login") ?? ""];
  const shown = DEMO.filter((category) => enabled[category.key]);

  return (
    <div className="landing">
      <section className="hero">
        <div className="hero-inner">
          <div className="hero-copy">
            <p className="hero-brand">MCBOT</p>
            <h1>서버 설정을 브라우저에서 바로 바꾸세요</h1>
            <p className="hero-lead">
              슬래시 명령어를 외우지 않아도 로그, 멤버 수 채널, /info 공개 범위를 한 화면에서 관리할 수 있어요. 저장하면
              봇에 바로 적용됩니다.
            </p>
            {notice && (
              <p className="hero-notice" role="alert">
                {notice}
              </p>
            )}
            <div className="hero-actions">
              {session.user ? (
                <Link className="button primary large" to="/servers">
                  내 서버 관리하기
                </Link>
              ) : (
                <a className="button primary large" href="/auth/login">
                  Discord로 로그인
                </a>
              )}
              {session.bot && (
                <a className="button on-dark large" href={session.bot.inviteUrl} target="_blank" rel="noreferrer">
                  서버에 봇 추가
                </a>
              )}
            </div>
            <p className="hero-fine">
              서버 소유자만 설정을 바꿀 수 있어요. 로그인할 때는 계정 이름과 참여 중인 서버 목록만 확인합니다.
            </p>
          </div>

          <div className="demo" aria-label="로그 설정 미리 보기">
            <p className="demo-title">스위치를 눌러 보세요</p>
            <div className="demo-switches">
              {DEMO.map((category) => (
                <div className="demo-switch" key={category.key} style={{ "--category": category.color } as React.CSSProperties}>
                  <span className="demo-dot" aria-hidden="true" />
                  <Switch
                    label={category.label}
                    checked={enabled[category.key]}
                    onChange={(checked) => setEnabled({ ...enabled, [category.key]: checked })}
                  />
                </div>
              ))}
            </div>
            <div className="demo-channel">
              <p className="demo-channel-name"># 서버-로그</p>
              {shown.length === 0 ? (
                <p className="demo-empty">켜진 로그가 없어요. 이 채널에는 아무것도 기록되지 않습니다.</p>
              ) : (
                <ul>
                  {shown.flatMap((category) =>
                    category.entries.map((entry) => (
                      <li key={category.key + entry.title} style={{ "--category": category.color } as React.CSSProperties}>
                        <strong>{entry.title}</strong>
                        <span className="demo-who">{entry.who}</span>
                        <span className="demo-detail">{entry.detail}</span>
                      </li>
                    )),
                  )}
                </ul>
              )}
            </div>
          </div>
        </div>
      </section>

      <section className="features">
        <h2>홈페이지에서 관리할 수 있는 것</h2>
        <dl>
          <div>
            <dt>로그</dt>
            <dd>
              메시지 삭제·수정, 멤버 입장·퇴장, 음성 채널 활동을 어느 채널에 기록할지 정합니다. 기록하지 않을 채널과 봇
              활동 무시도 설정할 수 있어요.
            </dd>
          </div>
          <div>
            <dt>멤버 수 채널</dt>
            <dd>음성 채널 이름에 현재 멤버 수를 표시합니다. 표시할 채널과 앞에 붙는 제목을 고를 수 있어요.</dd>
          </div>
          <div>
            <dt>/info 공개 범위</dt>
            <dd>멤버가 /info로 다른 멤버의 정보를 볼 수 있게 할지, 자기 정보만 보게 할지 정합니다.</dd>
          </div>
        </dl>
      </section>

      <footer className="footer">
        <span>
          {session.bot ? `MCBOT은 지금 ${session.bot.guildCount.toLocaleString("ko-KR")}개 서버에서 동작하고 있어요.` : "MCBOT"}
        </span>
        <span className="footer-links">
          {session.supportUrl && (
            <a href={session.supportUrl} target="_blank" rel="noreferrer">
              지원 서버
            </a>
          )}
          <a href="https://github.com/MCHDF/MCBOT-Policy" target="_blank" rel="noreferrer">
            개인정보 처리 방침
          </a>
        </span>
      </footer>
    </div>
  );
}
