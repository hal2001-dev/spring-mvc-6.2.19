package com.example.board.access;

import com.example.board.domain.PageResult;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AccessMonitorService {

    public static final int PAGE_SIZE = 30;

    private final AccessLogMapper repository;
    private final AccessLogWriter writer;

    public AccessMonitorService(AccessLogMapper repository, AccessLogWriter writer) {
        this.repository = repository;
        this.writer = writer;
    }

    public AccessStats.Overview overview(int hours) {
        return repository.overview(LocalDateTime.now().minusHours(hours));
    }

    public List<AccessStats.Endpoint> slowEndpoints(int hours) {
        return repository.slowEndpoints(LocalDateTime.now().minusHours(hours), 10);
    }

    public List<AccessStats.Session> sessions(int hours) {
        return repository.sessions(LocalDateTime.now().minusHours(hours), 20);
    }

    public PageResult<AccessLog> search(AccessLogSearch search) {
        int page = Math.max(search.getPage(), 1);
        long total = repository.count(search);
        var rows = repository.search(search, (page - 1) * PAGE_SIZE, PAGE_SIZE);
        return new PageResult<>(rows, page, PAGE_SIZE, total);
    }

    public long droppedCount() {
        return writer.droppedCount();
    }
}
