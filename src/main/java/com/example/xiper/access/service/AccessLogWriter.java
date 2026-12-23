package com.example.xiper.access.service;

import com.example.xiper.access.domain.AccessLog;
import com.example.xiper.access.mapper.AccessLogMapper;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

/**
 * 접속 로그 비동기 저장.
 * 요청 스레드는 큐에 넣기만 하고 바로 돌아간다. 큐(1만 건)가 가득 차면 버리고 건수만 센다
 * (DB 가 느려져도 사용자 요청이 막히지 않게 하기 위함).
 */
@Component
public class AccessLogWriter implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(AccessLogWriter.class);

    private final AccessLogMapper repository;
    private final ThreadPoolTaskExecutor executor;
    private final AtomicLong dropped = new AtomicLong();

    public AccessLogWriter(AccessLogMapper repository) {
        this.repository = repository;
        this.executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(10_000);
        executor.setThreadNamePrefix("access-log-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true); // 종료 시 남은 로그 저장
        executor.setAwaitTerminationSeconds(10);
        executor.initialize();
    }

    public void write(AccessLog entry) {
        try {
            executor.execute(() -> save(entry));
        } catch (TaskRejectedException e) {
            long count = dropped.incrementAndGet();
            if (count % 1000 == 1) {
                log.warn("접속 로그 큐가 가득 차서 버림 (누적 {}건)", count);
            }
        }
    }

    private void save(AccessLog entry) {
        try {
            repository.insert(entry);
        } catch (RuntimeException e) {
            log.warn("[{}] 접속 로그 저장 실패: {}", entry.traceId(), e.toString());
        }
    }

    public long droppedCount() {
        return dropped.get();
    }

    @Override
    public void destroy() {
        executor.shutdown();
    }
}
