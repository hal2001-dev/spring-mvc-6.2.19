package com.example.xiper.common.exception;

/**
 * 업무 오류의 최상위 예외.
 * <ul>
 *   <li>userMessage: 화면/JSON 으로 사용자에게 보여 줄 문장 (없으면 ErrorCode 기본 메시지)</li>
 *   <li>detail: 로그와 개발자용 상세 정보 (id 값, 원인 등). 사용자 메시지에는 넣지 않는다.</li>
 * </ul>
 * 다국어: 사용자 메시지는 messages*.properties 의 "error.{코드}" 키로 찾는다 (없으면 ErrorCode 기본 한국어).
 * 인자가 필요하면 {@link #withMessage(ErrorCode, String, String, Object...)} 로 키와 인자를 준다.
 * userMessage 문자열을 직접 주면 언어와 무관하게 그 문장이 그대로 나간다 (다국어 화면에서는 쓰지 말 것).
 * 처리는 {@link com.example.xiper.common.error.GlobalExceptionResolver} 가 한다.
 */
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;
    private final String userMessage;
    private final String detail;
    private final String messageKey;
    private final Object[] messageArgs;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, null, null, null);
    }

    public BusinessException(ErrorCode errorCode, String detail) {
        this(errorCode, null, detail, null);
    }

    public BusinessException(ErrorCode errorCode, String userMessage, String detail) {
        this(errorCode, userMessage, detail, null);
    }

    public BusinessException(ErrorCode errorCode, String userMessage, String detail, Throwable cause) {
        this(errorCode, userMessage, detail, cause, userMessage != null ? null : "error." + errorCode.name(), null);
    }

    protected BusinessException(ErrorCode errorCode, String userMessage, String detail, Throwable cause,
                                String messageKey, Object[] messageArgs) {
        super(detail != null ? detail : (userMessage != null ? userMessage : errorCode.message()), cause);
        this.errorCode = errorCode;
        this.userMessage = userMessage != null ? userMessage : errorCode.message();
        this.detail = detail;
        this.messageKey = messageKey;
        this.messageArgs = messageArgs;
    }

    /**
     * 메시지 키 + 인자로 만드는 업무 오류.
     * <pre>throw BusinessException.withMessage(ErrorCode.POST_FORBIDDEN_WORD, "error.POST_FORBIDDEN_WORD.word",
     *         "금지어 포함 field=title", word);</pre>
     * 키를 못 찾으면 ErrorCode 기본 메시지가 나간다.
     */
    public static BusinessException withMessage(ErrorCode errorCode, String messageKey, String detail, Object... args) {
        return new BusinessException(errorCode, null, detail, null, messageKey, args);
    }

    public ErrorCode getErrorCode() { return errorCode; }
    public String getUserMessage() { return userMessage; }
    public String getDetail() { return detail; }
    /** 다국어 키. 문장을 직접 준 경우 null. */
    public String getMessageKey() { return messageKey; }
    public Object[] getMessageArgs() { return messageArgs; }
}
