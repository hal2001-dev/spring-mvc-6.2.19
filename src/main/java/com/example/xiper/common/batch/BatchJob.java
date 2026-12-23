package com.example.xiper.common.batch;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 배치 메서드 표시. 이 어노테이션이 붙은 메서드는 {@code BatchMonitorAspect} 가
 * 클래스·메서드, 시작·종료 시간, 실행 서버, 성공 여부, 오류 원인을 batch_execution 테이블에 기록한다.
 *
 * <pre>
 * &#64;BatchJob(name = "post-statistics", description = "게시글 통계 집계")
 * &#64;Scheduled(cron = "${batch.post-statistics.cron}")
 * public String run() { ... }
 * </pre>
 *
 * 메서드가 값을 반환하면 그 문자열(최대 500자)이 실행 결과로 저장된다.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface BatchJob {

    /** 배치 이름. 비우면 "클래스명.메서드명". */
    String name() default "";

    /** 화면에 표시할 설명. */
    String description() default "";
}
