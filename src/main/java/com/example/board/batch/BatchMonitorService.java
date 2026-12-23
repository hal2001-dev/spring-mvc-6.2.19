package com.example.board.batch;

import com.example.board.domain.PageResult;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 모니터링 화면 조회용. */
@Service
@Transactional(readOnly = true)
public class BatchMonitorService {

    public static final int PAGE_SIZE = 20;

    private final BatchExecutionMapper repository;

    public BatchMonitorService(BatchExecutionMapper repository) {
        this.repository = repository;
    }

    public List<BatchJobSummary> summaries() {
        return repository.findSummaries(LocalDateTime.now().minusHours(24));
    }

    public List<String> jobNames() {
        return repository.findJobNames();
    }

    public PageResult<BatchExecution> search(String jobName, BatchStatus status, int page) {
        int current = Math.max(page, 1);
        long total = repository.count(jobName, status);
        var rows = repository.search(jobName, status, (current - 1) * PAGE_SIZE, PAGE_SIZE);
        return new PageResult<>(rows, current, PAGE_SIZE, total);
    }
}
