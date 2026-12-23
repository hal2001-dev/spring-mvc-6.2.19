package com.example.xiper.common.service;

/**
 * 서비스 권한 판단 — <b>여기를 구현해서 교체한다</b> (사용자·역할 ↔ 서비스 ID).
 *
 * <p>모든 /actions/{서비스ID}/** 요청에서 로그인 확인 뒤 한 번 호출된다 ({@code web.service.ServiceInterceptor}).
 * false 면 403 ACCESS_DENIED (화면은 오류 화면, API 는 JSON).
 *
 * <p>구현 방법: {@link LoggedInServiceAuthorizer} 를 지우거나 고치고, 이 인터페이스의 빈을 하나만 둔다.
 * 판단에 DB·캐시가 필요하면 Root 컨텍스트 빈(@Component)으로 만들면 Mapper·Service 를 주입받을 수 있다.
 * 요청마다 호출되므로 DB 조회 결과는 캐시할 것.
 */
public interface ServiceAuthorizer {

    boolean canAccess(ServiceRequest request);
}
