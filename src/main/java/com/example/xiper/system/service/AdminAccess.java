package com.example.xiper.system.service;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 관리자 화면 접근 판단. 템플릿에서도 쓴다: {@code th:if="${@adminAccess.canView(session.loginUser)}"}.
 * 사용자 ID 목록 방식은 샘플용 — 실제 권한(역할) 테이블이 생기면 이 클래스만 바꾸면 된다.
 */
@Component("adminAccess")
public class AdminAccess {

    private final boolean enabled;
    private final Set<String> adminIds;

    public AdminAccess(@Value("${sysinfo.enabled:false}") boolean enabled,
                       @Value("${admin.user-ids:}") String adminIds) {
        this.enabled = enabled;
        this.adminIds = Arrays.stream(adminIds.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isAdmin(String userId) {
        return userId != null && adminIds.contains(userId);
    }

    public boolean canView(String userId) {
        return enabled && isAdmin(userId);
    }
}
