package com.example.xiper.common.file;

/**
 * 첨부 파일을 쓰는 업무가 구현한다 (빈 하나 = 서비스 하나). 구현이 없는 서비스 주소로는 첨부 API 가 열리지 않는다.
 * <pre>
 * &#64;Component
 * public class OrderAttachmentOwner implements AttachmentOwner {
 *     public String serviceId() { return "order"; }
 *     public boolean allows(long orderId, String userId, Action action) {
 *         Order order = orderService.get(orderId);          // 없으면 예외 (404)
 *         return action == Action.READ || order.isEditableBy(userId);
 *     }
 * }
 * </pre>
 */
public interface AttachmentOwner {

    enum Action {
        /** 목록 조회·다운로드 */
        READ,
        /** 업로드 */
        ADD,
        /** 순서 변경 */
        REORDER,
        /** 개별 삭제 */
        DELETE
    }

    /** 접근하는 화면의 서비스 ID (/actions/{serviceId}/api/files/…). */
    String serviceId();

    /**
     * 파일의 소속. 보통 serviceId 와 같다.
     * 다른 화면의 파일을 다룰 때만 바꾼다 — 예: 서비스 "post-admin" 이 storeId "post" 의 파일을 관리자 규칙으로.
     */
    default String storeId() {
        return serviceId();
    }

    /**
     * userId 가 대상(refId)의 첨부에 action 을 할 수 있는지. 업무 화면과 같은 규칙을 쓴다.
     * 대상이 없으면 BusinessException(404), 권한이 없으면 예외가 아니라 false (403 은 공통에서) —
     * 화면에 보일 버튼을 정할 때도 부르기 때문이다. 동작마다 불리므로 가볍게.
     *
     * @param userId 로그인 사용자. 배치처럼 사용자 없이 부르면 null
     */
    boolean allows(long refId, String userId, Action action);
}
