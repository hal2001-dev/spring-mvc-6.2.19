package com.example.xiper.batch.domain;

import java.time.LocalDateTime;

/** batch_execution 한 행 = 배치 1회 실행 기록. */
public record BatchExecution(
        Long id,
        String jobName,
        String description,
        String className,
        String methodName,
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

    /** 화면 표시용 "PostStatisticsJob.run" (패키지 제외). 컬럼 추가 전 기록은 null. */
    public String methodText() {
        return className == null ? null : className.substring(className.lastIndexOf('.') + 1) + "." + methodName;
    }

    public String durationText() {
        return BatchFormats.duration(durationMs);
    }
}
