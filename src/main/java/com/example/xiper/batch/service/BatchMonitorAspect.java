package com.example.xiper.batch.service;

import com.example.xiper.batch.domain.BatchFormats;
import com.example.xiper.common.batch.BatchJob;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * {@link BatchJob} 메서드 실행을 감싸서 클래스·메서드, 시작/종료 시간, 실행 서버, 성공 여부, 오류 원인을 기록한다.
 *
 * <p>가장 바깥에서 실행되도록 순서를 최우선으로 둔다. 배치 메서드에 @Transactional 이 있으면
 * 커밋 실패까지 포함해서 성공/실패를 판단하게 된다.
 *
 * <p>예외는 기록만 하고 그대로 다시 던진다 (스케줄러·호출자의 기존 오류 처리 유지).
 */
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class BatchMonitorAspect {

    private static final Logger log = LoggerFactory.getLogger(BatchMonitorAspect.class);

    private final BatchExecutionRecorder recorder;

    public BatchMonitorAspect(BatchExecutionRecorder recorder) {
        this.recorder = recorder;
    }

    @Around("@annotation(com.example.xiper.common.batch.BatchJob)")
    public Object monitor(ProceedingJoinPoint joinPoint) throws Throwable {
        Method method = ((MethodSignature) joinPoint.getSignature()).getMethod();
        BatchJob batchJob = AnnotatedElementUtils.findMergedAnnotation(method, BatchJob.class);
        if (batchJob == null) {
            return joinPoint.proceed();
        }
        String jobName = jobName(joinPoint, batchJob);
        LocalDateTime startTime = LocalDateTime.now();
        long startNanos = System.nanoTime();

        Long executionId = recorder.start(jobName, batchJob.description(),
                AopUtils.getTargetClass(joinPoint.getTarget()).getName(), method.getName(), startTime);
        log.info("[BATCH] {} 시작 (executionId={}, server={})", jobName, executionId, recorder.server().name());

        try {
            Object result = joinPoint.proceed();
            long durationMs = elapsedMs(startNanos);
            recorder.success(executionId, LocalDateTime.now(), durationMs, result);
            log.info("[BATCH] {} 성공 ({}ms){}", jobName, durationMs, result == null ? "" : " - " + result);
            return result;
        } catch (Throwable e) {
            long durationMs = elapsedMs(startNanos);
            recorder.failure(executionId, LocalDateTime.now(), durationMs, e);
            // 스택 트레이스는 스케줄러 오류 핸들러가 남기므로 여기서는 요약만
            log.error("[BATCH] {} 실패 ({}ms) - {}", jobName, durationMs, BatchFormats.errorMessage(e));
            throw e;
        }
    }

    static String jobName(ProceedingJoinPoint joinPoint, BatchJob batchJob) {
        if (!batchJob.name().isBlank()) {
            return batchJob.name();
        }
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        return signature.getDeclaringType().getSimpleName() + "." + signature.getName();
    }

    private static long elapsedMs(long startNanos) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
    }
}
