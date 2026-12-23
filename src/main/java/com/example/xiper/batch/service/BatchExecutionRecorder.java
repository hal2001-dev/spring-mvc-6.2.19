package com.example.xiper.batch.service;

import com.example.xiper.batch.domain.BatchFormats;
import com.example.xiper.batch.domain.BatchStatus;
import com.example.xiper.batch.mapper.BatchExecutionMapper;
import com.example.xiper.common.ServerInfo;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 배치 실행 기록 저장.
 * <ul>
 *   <li>REQUIRES_NEW 트랜잭션으로 저장해서, 배치 자신의 트랜잭션이 롤백돼도 실패 기록은 남는다.</li>
 *   <li>기록 저장이 실패해도(예: DB 장애) 예외를 삼키고 경고 로그만 남겨 배치 실행은 막지 않는다.</li>
 * </ul>
 */
@Component
public class BatchExecutionRecorder implements SmartInitializingSingleton {

    private static final Logger log = LoggerFactory.getLogger(BatchExecutionRecorder.class);

    private final BatchExecutionMapper repository;
    private final ServerInfo server;
    private final TransactionTemplate requiresNew;

    public BatchExecutionRecorder(BatchExecutionMapper repository, ServerInfo server,
                                  PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.server = server;
        this.requiresNew = new TransactionTemplate(transactionManager);
        this.requiresNew.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public ServerInfo server() {
        return server;
    }

    /** @return 실행 기록 id. 저장 실패 시 null */
    public Long start(String jobName, String description, String className, String methodName, LocalDateTime startTime) {
        try {
            return requiresNew.execute(status -> repository.insertRunning(jobName, description, className, methodName,
                    server.name(), server.ip(), server.processId(), Thread.currentThread().getName(), startTime));
        } catch (RuntimeException e) {
            log.warn("[BATCH] {} 시작 기록 저장 실패: {}", jobName, e.toString());
            return null;
        }
    }

    public void success(Long executionId, LocalDateTime endTime, long durationMs, Object result) {
        finish(executionId, BatchStatus.SUCCESS, endTime, durationMs, BatchFormats.result(result), null, null);
    }

    public void failure(Long executionId, LocalDateTime endTime, long durationMs, Throwable error) {
        finish(executionId, BatchStatus.FAILED, endTime, durationMs, null,
                BatchFormats.errorMessage(error), BatchFormats.stackTrace(error));
    }

    private void finish(Long executionId, BatchStatus status, LocalDateTime endTime, long durationMs,
                        String result, String errorMessage, String errorStack) {
        if (executionId == null) {
            return;
        }
        try {
            requiresNew.executeWithoutResult(tx -> repository.finish(
                    executionId, status, endTime, durationMs, result, errorMessage, errorStack));
        } catch (RuntimeException e) {
            log.warn("[BATCH] executionId={} 종료 기록 저장 실패: {}", executionId, e.toString());
        }
    }

    /**
     * 기동 시(스케줄 시작 전) 이 서버의 RUNNING 기록을 ABORTED 로 정리한다.
     * 배치 실행 중 서버가 강제 종료되면 종료 기록이 남지 않기 때문이다.
     */
    @Override
    public void afterSingletonsInstantiated() {
        try {
            int count = repository.markAborted(server.name(), LocalDateTime.now(),
                    "종료 기록 없음: 실행 중 서버가 종료된 것으로 추정 (재기동 시 정리)");
            if (count > 0) {
                log.warn("[BATCH] 서버 {} 의 미종료 실행 기록 {}건을 ABORTED 로 정리했습니다.", server.name(), count);
            }
        } catch (RuntimeException e) {
            log.warn("[BATCH] 미종료 기록 정리 실패: {}", e.toString());
        }
    }
}
