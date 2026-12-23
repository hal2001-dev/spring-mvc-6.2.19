package com.example.xiper.access.domain;

import java.time.LocalDateTime;

/** access_log 한 행 = 요청 1건. */
public record AccessLog(
        Long id,
        String traceId,
        String sessionId,
        String userId,
        String clientIp,
        String userAgent,
        String serverName,
        String serverIp,
        Integer serverPort,
        String method,
        String uri,
        String queryString,
        String handlerPattern,
        String serviceId,
        int status,
        long durationMs,
        LocalDateTime startTime,
        LocalDateTime endTime,
        String errorCode) {
}
