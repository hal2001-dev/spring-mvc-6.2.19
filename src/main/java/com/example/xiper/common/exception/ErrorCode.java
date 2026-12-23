package com.example.xiper.common.exception;

import org.springframework.http.HttpStatus;

/**
 * 오류 코드 목록. 상태 코드와 사용자에게 보여 줄 기본 메시지를 한곳에서 관리한다.
 * 새 업무 오류는 여기에 추가하고 {@link BusinessException} 으로 던진다.
 */
public enum ErrorCode {

    // 공통
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값을 확인해 주세요."),
    BAD_REQUEST(HttpStatus.BAD_REQUEST, "요청 형식이 올바르지 않습니다."),
    LOGIN_REQUIRED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "이 화면을 볼 권한이 없습니다."),
    CSRF_INVALID(HttpStatus.FORBIDDEN, "보안 확인 값이 맞지 않습니다. 화면을 새로 고친 뒤 다시 시도해 주세요."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "요청하신 페이지를 찾을 수 없습니다."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "허용되지 않은 요청 방식입니다."),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "지원하지 않는 요청 형식입니다."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "일시적인 오류가 발생했습니다. 잠시 후 다시 시도해 주세요."),

    // 외부 시스템 연동 (HTTP·SFTP)
    EXTERNAL_ERROR(HttpStatus.BAD_GATEWAY, "외부 시스템과 통신하지 못했습니다. 잠시 후 다시 시도해 주세요."),
    EXTERNAL_TIMEOUT(HttpStatus.GATEWAY_TIMEOUT, "외부 시스템의 응답이 늦어지고 있습니다. 잠시 후 다시 시도해 주세요."),

    // 게시판
    POST_NOT_FOUND(HttpStatus.NOT_FOUND, "요청하신 게시글을 찾을 수 없습니다. 삭제되었거나 주소가 잘못되었습니다."),
    POST_FORBIDDEN_WORD(HttpStatus.BAD_REQUEST, "사용할 수 없는 단어가 포함되어 있습니다."),

    // 그리드
    GRID_NOT_FOUND(HttpStatus.NOT_FOUND, "요청하신 목록 정의를 찾을 수 없습니다."),
    GRID_INVALID_SORT(HttpStatus.BAD_REQUEST, "정렬할 수 없는 항목입니다."),
    GRID_FIELD_NOT_EDITABLE(HttpStatus.BAD_REQUEST, "수정할 수 없는 항목입니다."),

    // 첨부 파일
    FILE_NOT_FOUND(HttpStatus.NOT_FOUND, "파일을 찾을 수 없습니다. 이미 삭제되었을 수 있습니다."),
    FILE_EMPTY(HttpStatus.BAD_REQUEST, "내용이 없는 파일은 올릴 수 없습니다."),
    FILE_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "파일이 너무 큽니다."),
    FILE_TOO_MANY(HttpStatus.BAD_REQUEST, "더 이상 첨부할 수 없습니다."),
    FILE_TYPE_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "첨부할 수 없는 파일 형식입니다."),
    FILE_LIST_CHANGED(HttpStatus.CONFLICT, "첨부 목록이 그사이 바뀌었습니다. 다시 시도해 주세요.");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus status() { return status; }
    public String message() { return message; }

    /** Spring 표준 예외처럼 상태 코드만 아는 경우의 대응 코드. */
    public static ErrorCode fromStatus(int status) {
        return switch (status) {
            case 401 -> LOGIN_REQUIRED;
            case 404 -> NOT_FOUND;
            case 405 -> METHOD_NOT_ALLOWED;
            case 415 -> UNSUPPORTED_MEDIA_TYPE;
            default -> status >= 500 ? INTERNAL_ERROR : BAD_REQUEST;
        };
    }
}
