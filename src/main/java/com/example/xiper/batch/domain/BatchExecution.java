package com.example.xiper.batch.domain;

import java.time.LocalDateTime;

/** batch_execution 한 행 = 배치 1회 실행 기록. */
public record BatchExecution(
        Long id,
        String jobName,
        String description,
        String serverName,
        String serverIp,
        Long processId,
        String threadName,
        BatchStatus status,
        LocalDateTime startTime,
        LocalDateTime endTime,
        Long durationMs,
        String resultMessage,
        String errorMessage,
        String errorStack) {

    public String durationText() {
        return BatchFormats.duration(durationMs);
    }
}
