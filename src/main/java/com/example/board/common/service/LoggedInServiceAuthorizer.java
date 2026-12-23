package com.example.board.common.service;

import org.springframework.stereotype.Component;

/**
 * 기본 권한: 로그인한 사용자는 모든 서비스 허용. <b>실제 권한 구현으로 교체할 자리</b> ({@link ServiceAuthorizer}).
 */
@Component
public class LoggedInServiceAuthorizer implements ServiceAuthorizer {

    @Override
    public boolean canAccess(ServiceRequest request) {
        return request.userId() != null;
    }
}
