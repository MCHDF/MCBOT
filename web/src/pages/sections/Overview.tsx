import { Link } from "react-router-dom";
import { channelLabel } from "../../components/ChannelSelect";
import type { SectionProps } from "../Guild";

const date = (iso: string) => new Date(iso).toLocaleDateString("ko-KR", { year: "numeric", month: "long", day: "numeric" });
const number = (value: number) => value.toLocaleString("ko-KR");

export function Overview({ detail }: SectionProps) {
  const { guild, settings, channels, logCategories } = detail;
  const base = `/servers/${guild.id}`;
  const name = (id: string | null) => {
    const channel = channels.find((item) => item.id === id);
    return channel ? channelLabel(channel) : null;
  };

  const logLines = logCategories.map((category) => {
    const current = settings.log.categories[category.key];
    const target = name(current.channelId ?? settings.log.defaultChannelId);
    return { category, on: current.enabled, target };
  });
  const countChannel = name(settings.countChannel.channelId);

  return (
    <>
      <h1>{guild.name}</h1>
      <p className="page-lead">
        {date(guild.createdAt)}에 만든 서버 · MCBOT은 {date(guild.botJoinedAt)}부터 함께하고 있어요.
      </p>

      <dl className="stats">
        <div>
          <dt>멤버</dt>
          <dd>{number(guild.memberCount)}</dd>
          {guild.onlineCount !== null && <dd className="stat-sub">지금 접속 {number(guild.onlineCount)}명</dd>}
        </div>
        <div>
          <dt>채널</dt>
          <dd>{number(guild.textChannelCount + guild.voiceChannelCount)}</dd>
          <dd className="stat-sub">
            텍스트 {guild.textChannelCount} · 음성 {guild.voiceChannelCount}
          </dd>
        </div>
        <div>
          <dt>역할</dt>
          <dd>{number(guild.roleCount)}</dd>
        </div>
        <div>
          <dt>부스트</dt>
          <dd>{number(guild.boostCount)}</dd>
          <dd className="stat-sub">{guild.boostTier > 0 ? `${guild.boostTier}레벨` : "레벨 없음"}</dd>
        </div>
      </dl>

      <h2>지금 설정</h2>
      <ul className="status-list">
        {logLines.map(({ category, on, target }) => (
          <li key={category.key}>
            <span className={"status-dot" + (on ? " on" : "")} aria-hidden="true" />
            <span className="status-name">{category.label} 로그</span>
            <span className="status-value">{on ? (target ? `${target}에 기록 중` : "채널이 정해지지 않음") : "꺼짐"}</span>
            <Link to={`${base}/log`}>바꾸기</Link>
          </li>
        ))}
        <li>
          <span className={"status-dot" + (countChannel ? " on" : "")} aria-hidden="true" />
          <span className="status-name">멤버 수 채널</span>
          <span className="status-value">{countChannel ? `${countChannel}` : "꺼짐"}</span>
          <Link to={`${base}/count-channel`}>바꾸기</Link>
        </li>
        <li>
          <span className={"status-dot" + (settings.infoOthers ? " on" : "")} aria-hidden="true" />
          <span className="status-name">/info 공개 범위</span>
          <span className="status-value">{settings.infoOthers ? "다른 멤버의 정보도 볼 수 있음" : "자기 정보만 볼 수 있음"}</span>
          <Link to={`${base}/info`}>바꾸기</Link>
        </li>
      </ul>
    </>
  );
}
