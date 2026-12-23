package com.example.xiper.access.domain;

import java.time.LocalDateTime;

/** 모니터링 화면 집계 결과들. */
public final class AccessStats {

    private AccessStats() {
    }

    /** 기간 전체 요약. */
    public record Overview(Long requestCount, Long userCount, Long ipCount, Long sessionCount,
                           Double avgMs, Double p95Ms, Long maxMs, Long clientErrors, Long serverErrors) {
    }

    /** URL(핸들러 패턴)별 수행 시간. */
    public record Endpoint(String method, String handlerPattern, Long requestCount,
                           Double avgMs, Long maxMs, Long errorCount) {
    }

    /** 세션(사용자 접속)별: 첫 요청 = 접속 시간, 마지막 요청 종료 = 종료 시간. */
    public record Session(String sessionId, String userId, String clientIp, String serverName,
                          LocalDateTime firstAccess, LocalDateTime lastAccess,
                          Long requestCount, Long totalMs) {

        public long stayMinutes() {
            return java.time.Duration.between(firstAccess, lastAccess).toMinutes();
        }
    }
}
