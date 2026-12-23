package com.example.xiper.system.controller;

import com.example.xiper.common.RequestContext;
import com.example.xiper.common.exception.BusinessException;
import com.example.xiper.common.exception.ErrorCode;
import com.example.xiper.system.service.AdminAccess;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * /admin/** 접근 검사. 로그인 검사(ControlInterceptor) 뒤에 실행된다.
 * <ul>
 *   <li>sysinfo.enabled=false → 404 (운영에서 화면 자체가 없는 것처럼)</li>
 *   <li>admin.user-ids 에 없는 사용자 → 403 ACCESS_DENIED</li>
 * </ul>
 */
public class AdminInterceptor implements HandlerInterceptor {

    private final AdminAccess access;

    public AdminInterceptor(AdminAccess access) {
        this.access = access;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!access.isEnabled()) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "시스템 정보 화면 비활성 (sysinfo.enabled=false)");
        }
        HttpSession session = request.getSession(false);
        String userId = session == null ? null : (String) session.getAttribute(RequestContext.LOGIN_USER);
        if (!access.isAdmin(userId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED, "관리자 아님: " + userId);
        }
        return true;
    }
}
