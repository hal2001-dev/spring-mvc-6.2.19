package com.example.board.web.service;

import com.example.board.common.RequestContext;
import com.example.board.common.service.ServiceAuthorizer;
import com.example.board.common.service.ServicePaths;
import com.example.board.common.service.ServiceRequest;
import com.example.board.exception.BusinessException;
import com.example.board.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.MDC;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * /actions/{서비스ID}/** 공통 처리. 로그인 검사(ControlInterceptor) 다음에 실행된다.
 * <ol>
 *   <li>주소에서 서비스 ID 를 읽는다 → 등록되지 않은 ID 면 404</li>
 *   <li>요청 속성 {@link RequestContext#SERVICE_ID}·로그 MDC "serviceId" 에 둔다 (접속 로그·오류 로그에 기록)</li>
 *   <li>{@link ServiceAuthorizer} 로 권한 판단 → false 면 403 ACCESS_DENIED</li>
 * </ol>
 */
public class ServiceInterceptor implements HandlerInterceptor {

    public static final String MDC_KEY = "serviceId";

    private final ServiceRegistry registry;
    private final ServiceAuthorizer authorizer;

    public ServiceInterceptor(ServiceRegistry registry, ServiceAuthorizer authorizer) {
        this.registry = registry;
        this.authorizer = authorizer;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        String serviceId = ServicePaths.serviceId(path);
        if (serviceId == null || !registry.contains(serviceId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "등록되지 않은 서비스 ID: " + serviceId + " (" + path + ")");
        }
        request.setAttribute(RequestContext.SERVICE_ID, serviceId);
        MDC.put(MDC_KEY, serviceId);

        HttpSession session = request.getSession(false);
        String userId = session == null ? null : (String) session.getAttribute(RequestContext.LOGIN_USER);
        ServiceRequest access = new ServiceRequest(userId, serviceId, request.getMethod(), path, ServicePaths.isApi(path));
        if (!authorizer.canAccess(access)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED,
                    "서비스 권한 없음: user=" + userId + " service=" + serviceId + " " + request.getMethod());
        }
        return true;
    }

    /** 화면(템플릿)에 서비스 ID — 공통 head 의 <meta name="service-id"> → BoardUI.url(). */
    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler,
                           org.springframework.web.servlet.ModelAndView modelAndView) {
        if (modelAndView != null && (modelAndView.getViewName() == null || !modelAndView.getViewName().startsWith("redirect:"))) {
            modelAndView.addObject("serviceId", request.getAttribute(RequestContext.SERVICE_ID));
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        MDC.remove(MDC_KEY);
    }
}
