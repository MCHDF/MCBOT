import { SaveBar } from "../../components/SaveBar";
import { useSettingForm } from "../../useSettingForm";
import type { SectionProps } from "../Guild";

export function InfoSection({ detail, onSaved, onUnauthorized }: SectionProps) {
  const form = useSettingForm<boolean>({
    path: `/api/servers/${detail.guild.id}/info-others`,
    saved: detail.settings.infoOthers,
    toBody: (allowed) => ({ allowed }),
    onSaved,
    onUnauthorized,
  });

  return (
    <>
      <h1>/info 공개 범위</h1>
      <p className="page-lead">멤버가 /info 명령어로 누구의 정보를 볼 수 있는지 정합니다.</p>

      <fieldset className="choices">
        <legend className="visually-hidden">/info 공개 범위</legend>
        <label className="choice">
          <input type="radio" name="info" checked={form.draft} onChange={() => form.update(true)} />
          <span>
            <strong>다른 멤버의 정보도 볼 수 있음</strong>
            <span>누구나 /info로 서버의 다른 멤버를 조회할 수 있어요.</span>
          </span>
        </label>
        <label className="choice">
          <input type="radio" name="info" checked={!form.draft} onChange={() => form.update(false)} />
          <span>
            <strong>자기 정보만 볼 수 있음</strong>
            <span>/info로 자기 자신만 조회할 수 있어요. 다른 멤버를 고르면 안내 메시지가 나옵니다.</span>
          </span>
        </label>
      </fieldset>

      <SaveBar dirty={form.dirty} state={form.state} onSave={() => void form.save()} onReset={form.reset} />
    </>
  );
}
