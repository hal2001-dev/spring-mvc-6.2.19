package com.example.xiper.batch.service;

import com.example.xiper.batch.mapper.BatchExecutionMapper;
import com.example.xiper.common.batch.BatchJob;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 샘플 배치 3: 오래된 배치 실행 이력 삭제 (보관 기간 batch.history.retention-days). */
@Component
public class BatchHistoryCleanupJob {

    private final BatchExecutionMapper repository;
    private final int retentionDays;

    public BatchHistoryCleanupJob(BatchExecutionMapper repository,
                                  @Value("${batch.history.retention-days:30}") int retentionDays) {
        this.repository = repository;
        this.retentionDays = retentionDays;
    }

    @BatchJob(name = "batch-history-cleanup", description = "배치 실행 이력 정리")
    @Scheduled(cron = "${batch.history-cleanup.cron}")
    @Transactional
    public String run() {
        int deleted = repository.deleteOlderThan(LocalDateTime.now().minusDays(retentionDays));
        return retentionDays + "일 이전 이력 " + deleted + "건 삭제";
    }
}
