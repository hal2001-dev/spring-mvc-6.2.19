package com.example.xiper.access.domain;

/** 접속 로그 검색 조건 (쿼리 파라미터 바인딩). */
public class AccessLogSearch {

    private String userId;
    private String clientIp;
    private String sessionId;
    private String traceId;
    private String uri;
    private String serviceId;
    /** 2 → 2xx, 4 → 4xx, 5 → 5xx */
    private Integer statusClass;
    /** 이 값(ms) 이상 걸린 요청만 */
    private Long minDurationMs;
    private int page = 1;

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getClientIp() { return clientIp; }
    public void setClientIp(String clientIp) { this.clientIp = clientIp; }
    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }
    public String getTraceId() { return traceId; }
    public void setTraceId(String traceId) { this.traceId = traceId; }
    public String getServiceId() { return serviceId; }
    public void setServiceId(String serviceId) { this.serviceId = serviceId; }
    public String getUri() { return uri; }
    public void setUri(String uri) { this.uri = uri; }
    public Integer getStatusClass() { return statusClass; }
    public void setStatusClass(Integer statusClass) { this.statusClass = statusClass; }
    public Long getMinDurationMs() { return minDurationMs; }
    public void setMinDurationMs(Long minDurationMs) { this.minDurationMs = minDurationMs; }
    public int getPage() { return page; }
    public void setPage(int page) { this.page = page; }
}
