import { ChannelSelect } from "../../components/ChannelSelect";
import { Switch } from "../../components/Chrome";
import { SaveBar } from "../../components/SaveBar";
import { useSettingForm } from "../../useSettingForm";
import type { SectionProps } from "../Guild";

interface Draft {
  enabled: boolean;
  channelId: string | null;
  title: string;
}

const MAX_TITLE = 90;

export function CountChannelSection({ detail, onSaved, onUnauthorized }: SectionProps) {
  const saved = detail.settings.countChannel;
  const form = useSettingForm<Draft>({
    path: `/api/servers/${detail.guild.id}/count-channel`,
    saved: { enabled: saved.channelId !== null, channelId: saved.channelId, title: saved.title },
    toBody: (draft) => (draft.enabled ? { channelId: draft.channelId, title: draft.title } : { channelId: null }),
    onSaved,
    onUnauthorized,
  });
  const { draft } = form;
  const channel = detail.channels.find((item) => item.id === draft.channelId);
  const title = draft.title.trim() || saved.defaultTitle;
  // 켰는데 채널을 고르지 않았으면 저장할 수 없음
  const incomplete = draft.enabled && draft.channelId === null;

  return (
    <>
      <h1>멤버 수 채널</h1>
      <p className="page-lead">
        음성 채널 하나의 이름을 현재 멤버 수로 바꿔 둡니다. 멤버가 들어오거나 나가면 숫자가 바뀌어요.
      </p>

      <div className="field-row">
        <Switch
          label="멤버 수 채널 사용"
          checked={draft.enabled}
          onChange={(enabled) => form.update({ ...draft, enabled })}
        />
      </div>

      {draft.enabled && (
        <>
          <div className="field">
            <label htmlFor="count-channel">표시할 음성 채널</label>
            <ChannelSelect
              id="count-channel"
              channels={detail.channels}
              types={["VOICE"]}
              value={draft.channelId}
              onChange={(channelId) => form.update({ ...draft, channelId })}
              emptyLabel="채널을 고르세요"
              flagMissing
            />
            <p className="hint">
              이 채널의 이름이 통째로 바뀌어요. 표시 전용으로 쓸 채널을 고르고, 멤버가 들어오지 못하게 하려면 Discord에서
              @everyone의 연결 권한을 꺼 두세요.
            </p>
            {channel && channel.missingPermissions.length > 0 && (
              <p className="warning">
                봇에게 이 채널의 채널 보기 · 연결 · 채널 관리하기 권한이 모두 있어야 이름을 바꿀 수 있어요. Discord에서
                권한을 준 뒤 저장해 주세요.
              </p>
            )}
          </div>

          <div className="field">
            <label htmlFor="count-title">숫자 앞에 붙는 제목</label>
            <input
              id="count-title"
              className="input"
              value={draft.title}
              maxLength={MAX_TITLE}
              placeholder={saved.defaultTitle}
              onChange={(event) => form.update({ ...draft, title: event.target.value })}
            />
            <p className="hint">비워 두면 “{saved.defaultTitle}”을 써요.</p>
          </div>

          <div className="preview">
            <span className="preview-label">채널 이름 미리 보기</span>
            <span className="preview-channel">
              🔊 {title} {saved.memberCount.toLocaleString("en-US").replace(/,/g, "")}
            </span>
          </div>
        </>
      )}

      {incomplete && form.dirty ? (
        <div className="savebar" role="status">
          <div className="savebar-text">표시할 음성 채널을 골라야 저장할 수 있어요.</div>
          <div className="savebar-actions">
            <button className="button quiet" onClick={form.reset}>
              되돌리기
            </button>
          </div>
        </div>
      ) : (
        <SaveBar dirty={form.dirty} state={form.state} onSave={() => void form.save()} onReset={form.reset} />
      )}
    </>
  );
}
