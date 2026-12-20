import type { Channel } from "../types";

const PREFIX: Record<string, string> = { TEXT: "#", NEWS: "#", FORUM: "#", MEDIA: "#", VOICE: "🔊", STAGE: "🔊" };

export function channelLabel(channel: Channel): string {
  return `${PREFIX[channel.type] ?? ""} ${channel.name}`.trim();
}

/**
 * 채널 고르기. Discord의 카테고리대로 묶어서 보여 준다.
 * 봇에게 권한이 없는 채널도 고를 수는 있게 두고 표시만 한다 (권한을 준 뒤 저장할 수 있도록).
 */
export function ChannelSelect(props: {
  id?: string;
  channels: Channel[];
  /** 고를 수 있는 채널 종류 */
  types: string[];
  value: string | null;
  onChange: (channelId: string | null) => void;
  /** 아무것도 고르지 않은 상태의 글자 */
  emptyLabel: string;
  /** 목록에서 뺄 채널 */
  exclude?: string[];
  disabled?: boolean;
  /** 권한 부족 표시를 할지 */
  flagMissing?: boolean;
}) {
  const selectable = props.channels.filter(
    (channel) => props.types.includes(channel.type) && !props.exclude?.includes(channel.id),
  );
  const categories = props.channels.filter((channel) => channel.type === "CATEGORY");
  const groups = [
    { id: null as string | null, name: "카테고리 없음" },
    ...categories.map((category) => ({ id: category.id as string | null, name: category.name })),
  ]
    .map((group) => ({ ...group, channels: selectable.filter((channel) => channel.parentId === group.id) }))
    .filter((group) => group.channels.length > 0);
  // 설정에 남아 있지만 목록에 없는 채널 (삭제됐거나 종류가 바뀜)
  const unknown = props.value !== null && !selectable.some((channel) => channel.id === props.value);

  const option = (channel: Channel) => (
    <option key={channel.id} value={channel.id}>
      {channelLabel(channel)}
      {props.flagMissing && channel.missingPermissions.length > 0 ? " (봇 권한 부족)" : ""}
    </option>
  );

  return (
    <select
      id={props.id}
      className="select"
      value={props.value ?? ""}
      disabled={props.disabled}
      onChange={(event) => props.onChange(event.target.value || null)}
    >
      <option value="">{props.emptyLabel}</option>
      {unknown && <option value={props.value!}>찾을 수 없는 채널</option>}
      {groups.map((group) =>
        group.id === null && groups.length === 1 ? (
          group.channels.map(option)
        ) : (
          <optgroup key={group.id ?? "none"} label={group.name}>
            {group.channels.map(option)}
          </optgroup>
        ),
      )}
    </select>
  );
}
