package com.example.xiper.common.http;

import com.example.xiper.common.exception.ExternalException;

/**
 * HTTP 호출 실패. 상대가 오류로 응답했으면 status·body 가 있고, 연결 실패·시간 초과면 status 는 0.
 * body 에는 개인정보가 있을 수 있어 메시지·로그에 넣지 않는다.
 */
public class HttpApiException extends ExternalException {

    private final int status;
    private final String body;

    HttpApiException(String detail, int status, String body) {
        super(false, detail, null);
        this.status = status;
        this.body = body;
    }

    HttpApiException(boolean timeout, String detail, Throwable cause) {
        super(timeout, detail, cause);
        this.status = 0;
        this.body = "";
    }

    public int getStatus() { return status; }
    /** 상대가 보낸 오류 본문 (앞 8KB). */
    public String getBody() { return body; }
}
