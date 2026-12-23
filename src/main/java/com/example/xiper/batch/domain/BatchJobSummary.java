package com.example.xiper.batch.domain;

import java.time.LocalDateTime;

/** 배치별 마지막 실행 상태 + 최근 24시간 실행/실패 횟수. */
public record BatchJobSummary(
        String jobName,
        String description,
        BatchStatus status,
        LocalDateTime startTime,
        LocalDateTime endTime,
        Long durationMs,
        String serverName,
        String errorMessage,
        Long runCount,
        Long failCount) {

    public String durationText() {
        return BatchFormats.duration(durationMs);
    }
}
