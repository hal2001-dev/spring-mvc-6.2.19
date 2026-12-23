package com.example.board.common.service;

/**
 * 권한 판단 재료.
 *
 * @param userId    로그인 사용자 (로그인 검사 뒤라 null 아님)
 * @param serviceId 주소의 서비스 ID (/actions/{serviceId}/…)
 * @param method    HTTP 메서드 (GET 조회 / POST·PUT·PATCH·DELETE 변경 — 구분이 필요하면 사용)
 * @param path      contextRoot 를 뺀 전체 경로 (/actions/post/23/edit)
 * @param api       /actions/{serviceId}/api/… (JSON) 인가
 */
public record ServiceRequest(String userId, String serviceId, String method, String path, boolean api) {

    public boolean readOnly() {
        return "GET".equals(method) || "HEAD".equals(method);
    }
}
