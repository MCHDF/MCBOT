import { ApiError } from "../api";

export type SaveState = { kind: "idle" } | { kind: "saving" } | { kind: "saved" } | { kind: "error"; error: ApiError };

/** 바뀐 내용이 있을 때만 화면 아래에 붙는 저장 막대. 저장 결과와 봇이 알려 준 문제도 여기서 보여 준다. */
export function SaveBar(props: { dirty: boolean; state: SaveState; onSave: () => void; onReset: () => void }) {
  const { dirty, state } = props;
  if (!dirty && state.kind === "idle") return null;

  return (
    <div className={"savebar" + (state.kind === "error" ? " has-error" : "")} role="status">
      <div className="savebar-text">
        {state.kind === "error" ? (
          <>
            <strong>{state.error.message}</strong>
            {state.error.problems.length > 0 && (
              <ul>
                {state.error.problems.map((problem) => (
                  <li key={problem}>{problem}</li>
                ))}
              </ul>
            )}
          </>
        ) : state.kind === "saved" && !dirty ? (
          <strong className="saved">저장했어요. 봇에 바로 적용됐어요.</strong>
        ) : (
          <span>저장하지 않은 변경 사항이 있어요.</span>
        )}
      </div>
      {dirty && (
        <div className="savebar-actions">
          <button className="button quiet" onClick={props.onReset} disabled={state.kind === "saving"}>
            되돌리기
          </button>
          <button className="button primary" onClick={props.onSave} disabled={state.kind === "saving"}>
            {state.kind === "saving" ? "저장하는 중…" : "변경 사항 저장"}
          </button>
        </div>
      )}
    </div>
  );
}
