import { channelLabel, ChannelSelect } from "../../components/ChannelSelect";
import { Switch } from "../../components/Chrome";
import { SaveBar } from "../../components/SaveBar";
import type { Channel, LogCategoryDef, LogCategorySettings, LogSettings } from "../../types";
import { useSettingForm } from "../../useSettingForm";
import type { SectionProps } from "../Guild";

const MAX_EXCLUDED = 25;

export function LogSection({ detail, onSaved, onUnauthorized }: SectionProps) {
  const form = useSettingForm<LogSettings>({
    path: `/api/servers/${detail.guild.id}/log`,
    saved: detail.settings.log,
    onSaved,
    onUnauthorized,
  });
  const { draft } = form;
  const setCategory = (key: string, next: LogCategorySettings) =>
    form.update({ ...draft, categories: { ...draft.categories, [key]: next } });

  return (
    <>
      <h1>로그</h1>
      <p className="page-lead">서버에서 일어난 일을 채널에 기록합니다. 종류마다 따로 켜고 끌 수 있어요.</p>

      <div className="field">
        <label htmlFor="log-default">기본 로그 채널</label>
        <ChannelSelect
          id="log-default"
          channels={detail.channels}
          types={["TEXT"]}
          value={draft.defaultChannelId}
          onChange={(defaultChannelId) => form.update({ ...draft, defaultChannelId })}
          emptyLabel="정하지 않음"
          flagMissing
        />
        <p className="hint">아래에서 채널을 따로 정하지 않은 로그는 모두 여기에 기록돼요.</p>
      </div>

      {detail.logCategories.map((category) => (
        <CategoryEditor
          key={category.key}
          category={category}
          channels={detail.channels}
          defaultChannelId={draft.defaultChannelId}
          value={draft.categories[category.key]}
          onChange={(next) => setCategory(category.key, next)}
        />
      ))}

      <SaveBar dirty={form.dirty} state={form.state} onSave={() => void form.save()} onReset={form.reset} />
    </>
  );
}

function CategoryEditor(props: {
  category: LogCategoryDef;
  channels: Channel[];
  defaultChannelId: string | null;
  value: LogCategorySettings;
  onChange: (next: LogCategorySettings) => void;
}) {
  const { category, channels, value, onChange } = props;
  const id = `log-${category.key}`;
  const target = channels.find((channel) => channel.id === (value.channelId ?? props.defaultChannelId));
  const missing = target
    ? category.requiredPermissions.filter((permission) => target.missingPermissions.includes(permission.key))
    : [];
  const excluded = value.excludedChannels
    .map((channelId) => channels.find((channel) => channel.id === channelId) ?? null)
    .map((channel, index) => ({ id: value.excludedChannels[index], channel }));

  const toggleEvent = (key: string, checked: boolean) =>
    onChange({
      ...value,
      // 봇이 정의한 순서를 유지
      events: category.events.map((event) => event.key).filter((k) => (k === key ? checked : value.events.includes(k))),
    });

  return (
    <section className="category" style={{ "--category": category.color } as React.CSSProperties} aria-labelledby={id}>
      <header className="category-head">
        <h2 id={id}>{category.label}</h2>
        <Switch
          label={`${category.label} 로그 ${value.enabled ? "켜짐" : "꺼짐"}`}
          hideLabel
          checked={value.enabled}
          onChange={(enabled) => onChange({ ...value, enabled })}
        />
      </header>

      {value.enabled && (
        <div className="category-body">
          <div className="field">
            <label htmlFor={`${id}-channel`}>기록할 채널</label>
            <ChannelSelect
              id={`${id}-channel`}
              channels={channels}
              types={["TEXT"]}
              value={value.channelId}
              onChange={(channelId) => onChange({ ...value, channelId })}
              emptyLabel="기본 로그 채널 사용"
              flagMissing
            />
            {!target && <p className="warning">기록할 채널이 없어요. 기본 로그 채널을 정하거나 여기서 채널을 골라 주세요.</p>}
            {target && missing.length > 0 && (
              <p className="warning">
                봇에게 {channelLabel(target)} 채널의 {missing.map((permission) => permission.label).join(", ")} 권한이
                없어요. Discord에서 권한을 준 뒤 저장해 주세요.
              </p>
            )}
          </div>

          <fieldset className="field">
            <legend>기록할 일</legend>
            <div className="checks">
              {category.events.map((event) => (
                <label className="check" key={event.key}>
                  <input
                    type="checkbox"
                    checked={value.events.includes(event.key)}
                    onChange={(e) => toggleEvent(event.key, e.target.checked)}
                  />
                  <span>
                    <strong>{event.label}</strong>
                    <span>{event.description}</span>
                  </span>
                </label>
              ))}
            </div>
            {value.events.length === 0 && <p className="warning">하나 이상 골라야 저장할 수 있어요.</p>}
          </fieldset>

          {category.exclusionChannelTypes.length > 0 && (
            <div className="field">
              <label htmlFor={`${id}-exclude`}>기록하지 않을 채널</label>
              {excluded.length > 0 && (
                <ul className="chips">
                  {excluded.map((item) => (
                    <li key={item.id}>
                      {item.channel ? channelLabel(item.channel) : "찾을 수 없는 채널"}
                      <button
                        type="button"
                        aria-label={`${item.channel?.name ?? "찾을 수 없는 채널"} 빼기`}
                        onClick={() =>
                          onChange({ ...value, excludedChannels: value.excludedChannels.filter((c) => c !== item.id) })
                        }
                      >
                        ×
                      </button>
                    </li>
                  ))}
                </ul>
              )}
              {excluded.length < MAX_EXCLUDED ? (
                <ChannelSelect
                  id={`${id}-exclude`}
                  channels={channels}
                  types={category.exclusionChannelTypes}
                  value={null}
                  exclude={value.excludedChannels}
                  onChange={(channelId) =>
                    channelId && onChange({ ...value, excludedChannels: [...value.excludedChannels, channelId] })
                  }
                  emptyLabel="채널 추가…"
                />
              ) : (
                <p className="hint">{MAX_EXCLUDED}개까지 정할 수 있어요.</p>
              )}
              <p className="hint">로그에 남기고 싶지 않은 채널을 골라 두세요. 스레드는 상위 채널을 따라가요.</p>
            </div>
          )}

          <div className="field-row">
            <Switch
              label={category.botsTitle}
              checked={value.ignoreBots}
              disabled={!category.botsToggleable}
              onChange={(ignoreBots) => onChange({ ...value, ignoreBots })}
            />
            <p className="hint">{category.botsHint}</p>
          </div>
        </div>
      )}
    </section>
  );
}
