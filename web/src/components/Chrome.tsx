import { Link } from "react-router-dom";
import { useSession } from "../App";

/** 로그인한 화면 위쪽의 막대 */
export function TopBar({ children }: { children?: React.ReactNode }) {
  const { session, logout } = useSession();
  const user = session.user;
  return (
    <header className="topbar">
      <Link to={user ? "/servers" : "/"} className="wordmark">
        MCBOT <span>관리</span>
      </Link>
      <div className="topbar-middle">{children}</div>
      {user && (
        <div className="topbar-user">
          {user.avatarUrl && <img src={user.avatarUrl} alt="" width={28} height={28} />}
          <span className="topbar-name">{user.name}</span>
          <button className="button quiet" onClick={() => void logout()}>
            로그아웃
          </button>
        </div>
      )}
    </header>
  );
}

/** 서버 아이콘. 아이콘이 없으면 Discord처럼 이름 첫 글자를 보여 준다. */
export function GuildIcon({ name, iconUrl, size = 44 }: { name: string; iconUrl: string | null; size?: number }) {
  if (iconUrl) {
    return <img className="guild-icon" src={iconUrl} alt="" width={size} height={size} />;
  }
  return (
    <span className="guild-icon placeholder" style={{ width: size, height: size, fontSize: size * 0.42 }} aria-hidden="true">
      {[...name.trim()][0] ?? "?"}
    </span>
  );
}

export function Switch(props: {
  checked: boolean;
  onChange: (checked: boolean) => void;
  label: string;
  disabled?: boolean;
  /** 화면에 글자를 따로 적었을 때는 스위치 옆 글자를 숨김 */
  hideLabel?: boolean;
}) {
  return (
    <label className={"switch" + (props.disabled ? " disabled" : "")}>
      <input
        type="checkbox"
        role="switch"
        checked={props.checked}
        disabled={props.disabled}
        onChange={(event) => props.onChange(event.target.checked)}
      />
      <span className="switch-track" aria-hidden="true" />
      <span className={props.hideLabel ? "visually-hidden" : "switch-label"}>{props.label}</span>
    </label>
  );
}
