package com.example.xiper.common.error;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * 오류 응답. JSON 으로 그대로 직렬화되고, HTML 오류 화면의 모델로도 쓰인다.
 * timestamp 는 ObjectMapper 설정(JavaTimeModule 유무)과 무관하게 직렬화되도록 ISO-8601 문자열로 둔다.
 * <pre>
 * {
 *   "status": 404,
 *   "code": "POST_NOT_FOUND",
 *   "message": "요청하신 게시글을 찾을 수 없습니다. ...",   ← 사용자 메시지
 *   "path": "/api/posts/99",
 *   "traceId": "3f2a9c1b04de",                           ← 접속 로그·서버 로그 검색용
 *   "timestamp": "2026-12-22T17:30:00+09:00",
 *   "detail": "post id=99 없음",                         ← error.include-detail=true 일 때만
 *   "fieldErrors": [{"field": "title", "rejectedValue": "", "message": "제목을 입력하세요."}]
 * }
 * </pre>
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ErrorResponse(
        int status,
        String code,
        String message,
        String path,
        String traceId,
        String timestamp,
        String detail,
        List<FieldError> fieldErrors) {

    public record FieldError(String field, Object rejectedValue, String message) {
    }
}
