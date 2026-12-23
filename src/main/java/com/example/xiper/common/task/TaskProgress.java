package com.example.xiper.common.task;

/**
 * XiperUI.pollProgress 가 읽는 진행 상태.
 *
 * @param percent 0~100
 * @param status  RUNNING / DONE / FAILED
 */
public record TaskProgress(String id, int percent, String status, String message) {
}
