package com.example.xiper.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * 배치 실행 환경: @Scheduled 스케줄러 + @Aspect(배치 모니터링) 활성화.
 */
@Configuration
@EnableScheduling
@EnableAspectJAutoProxy
public class BatchConfig {

    /** 기본 스케줄러는 스레드 1개라 배치끼리 서로 막는다. 이름이 taskScheduler 여야 @Scheduled 가 사용한다. */
    @Bean(destroyMethod = "shutdown")
    public ThreadPoolTaskScheduler taskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(4);
        scheduler.setThreadNamePrefix("batch-");
        // 종료 시 실행 중인 배치가 끝날 때까지 최대 30초 대기 → 종료 시간/결과가 기록되도록
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(30);
        return scheduler;
    }
}
