package com.example.xiper.access.service;

import com.example.xiper.access.mapper.AccessLogMapper;
import com.example.xiper.common.batch.BatchJob;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 오래된 접속 로그 삭제 (보관 기간 access-log.retention-days). */
@Component
public class AccessLogCleanupJob {

    private final AccessLogMapper repository;
    private final int retentionDays;

    public AccessLogCleanupJob(AccessLogMapper repository,
                               @Value("${access-log.retention-days:30}") int retentionDays) {
        this.repository = repository;
        this.retentionDays = retentionDays;
    }

    @BatchJob(name = "access-log-cleanup", description = "접속 로그 정리")
    @Scheduled(cron = "${batch.access-log-cleanup.cron}")
    public String run() {
        int deleted = repository.deleteOlderThan(LocalDateTime.now().minusDays(retentionDays));
        return retentionDays + "일 이전 접속 로그 " + deleted + "건 삭제";
    }
}
