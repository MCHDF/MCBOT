package me.mchdf.mcbot.dashboard;

import java.util.List;

/** 대시보드 API가 오류 응답으로 바꿔 보내는 예외. */
public class ApiException extends Exception {

    public final int status;
    /** 웹 서버가 구분에 쓰는 오류 코드 (예: {@code not_owner}) */
    public final String code;
    /** 관리자에게 그대로 보여 줄 수 있는 세부 문제 목록 */
    public final List<String> problems;

    public ApiException(int status, String code, String message) {
        this(status, code, message, List.of());
    }

    public ApiException(int status, String code, String message, List<String> problems) {
        super(message);
        this.status = status;
        this.code = code;
        this.problems = List.copyOf(problems);
    }

    public static ApiException badRequest(String message) {
        return new ApiException(400, "bad_request", message);
    }

    public static ApiException invalid(List<String> problems) {
        return new ApiException(422, "invalid_settings", "설정을 저장할 수 없어요.", problems);
    }

    public static ApiException saveFailed() {
        return new ApiException(500, "save_failed", "설정을 저장하지 못했어요. 잠시 후 다시 시도해 주세요.");
    }
}
