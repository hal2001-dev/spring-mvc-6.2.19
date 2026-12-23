package com.example.xiper.batch.domain;

public enum BatchStatus {
    /** 실행 중 */
    RUNNING,
    /** 정상 종료 */
    SUCCESS,
    /** 예외로 종료 */
    FAILED,
    /** 실행 중에 서버가 내려가 종료 기록이 없음 (재기동 시 정리) */
    ABORTED
}
