package com.example.board.common;

import java.util.UUID;

/** 요청 단위로 공유하는 request attribute·session 키 모음. */
public final class RequestContext {

    /** 요청 추적 ID. AccessLogFilter 가 만들고 오류 응답·로그(MDC)·접속 로그가 같이 쓴다. */
    public static final String TRACE_ID = "traceId";

    /** GlobalExceptionResolver 가 처리한 오류 코드 → 접속 로그에 기록. */
    public static final String ERROR_CODE = RequestContext.class.getName() + ".errorCode";

    /** 서비스 ID (/actions/{serviceId}/…). ServiceInterceptor 가 둔다 → 접속 로그·권한. */
    public static final String SERVICE_ID = RequestContext.class.getName() + ".serviceId";

    /** 로그인 사용자 ID (session attribute). */
    public static final String LOGIN_USER = "loginUser";

    private RequestContext() {
    }

    public static String newTraceId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}
