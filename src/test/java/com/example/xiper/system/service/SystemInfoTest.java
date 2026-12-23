package com.example.xiper.system.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.xiper.common.RequestContext;
import com.example.xiper.common.exception.BusinessException;
import com.example.xiper.common.exception.ErrorCode;
import com.example.xiper.system.controller.AdminInterceptor;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.support.ResourcePropertySource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class SystemInfoTest {

    @AfterEach
    void clear() {
        System.clearProperty("db.pool-size");
        System.clearProperty("db.password");
    }

    @Test
    void 민감한_키와_값_속_비밀번호는_가린다() {
        assertThat(Masking.value("db.password", "board")).isEqualTo(Masking.MASK);
        assertThat(Masking.value("api.secret-key", "x")).isEqualTo(Masking.MASK);
        assertThat(Masking.value("oauth.client.token", "x")).isEqualTo(Masking.MASK);
        assertThat(Masking.value("db.password", "")).isEmpty();               // 비어 있는지는 보이게
        assertThat(Masking.value("db.url", "jdbc:postgresql://u:pw@h:5439/db?password=pw&ssl=true"))
                .isEqualTo("jdbc:postgresql://u:******@h:5439/db?password=******&ssl=true");
        assertThat(Masking.value("grid.reload", "true")).isEqualTo("true");
        assertThat(Masking.value("access-log.exclude-paths", "/css/**")).isEqualTo("/css/**");
    }

    @Test
    void 관리자_화면_접근_규칙() {
        AdminInterceptor on = new AdminInterceptor(new AdminAccess(true, " admin , ops "));
        assertThat(on.preHandle(request("ops"), new MockHttpServletResponse(), null)).isTrue();
        assertThatThrownBy(() -> on.preHandle(request("hong"), new MockHttpServletResponse(), null))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.ACCESS_DENIED));
        assertThatThrownBy(() -> on.preHandle(new MockHttpServletRequest(), new MockHttpServletResponse(), null))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.ACCESS_DENIED));

        AdminInterceptor off = new AdminInterceptor(new AdminAccess(false, "admin"));
        assertThatThrownBy(() -> off.preHandle(request("admin"), new MockHttpServletResponse(), null))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND));
        assertThat(new AdminAccess(true, "").canView("admin")).isFalse();     // 비어 있으면 아무도
    }

    @Test
    void 설정은_파일의_키만_실제_값과_출처를_가려서() throws Exception {
        System.setProperty("db.pool-size", "33");
        System.setProperty("db.password", "from-system");
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().addLast(new ResourcePropertySource("class path resource [context.properties]",
                new org.springframework.core.io.support.EncodedResource(
                        new org.springframework.core.io.ClassPathResource("context.properties"), "UTF-8")));
        SystemInfoService service = new SystemInfoService(env, null, null, null, null, null, null, null);

        Map<String, SystemInfoService.ConfigEntry> config = service.config().stream()
                .collect(Collectors.toMap(SystemInfoService.ConfigEntry::key, c -> c));

        assertThat(config).containsKeys("db.url", "grid.reload", "sysinfo.enabled")
                .doesNotContainKeys("java.home", "user.home", "PATH");             // 파일에 없는 키는 안 보인다
        assertThat(config.get("db.pool-size").value()).isEqualTo("33");
        assertThat(config.get("db.pool-size").fileValue()).isEqualTo("10");
        assertThat(config.get("db.pool-size").source()).startsWith("시스템 속성");
        assertThat(config.get("db.pool-size").overridden()).isTrue();
        assertThat(config.get("db.password").value()).isEqualTo(Masking.MASK);   // 바뀐 값도 가린다
        assertThat(config.get("db.password").fileValue()).isEqualTo(Masking.MASK);
        assertThat(config.get("grid.reload").source()).isEqualTo("context.properties");
        assertThat(config.get("sysinfo.enabled").description()).contains("404");  // 바로 위 주석이 설명
    }

    @Test
    void 메시지는_언어별_누락을_표시() {
        SystemInfoService service = new SystemInfoService(null, null, null, null, null, null, null, null);
        Map<String, SystemInfoService.MessageEntry> messages = service.messages().stream()
                .collect(Collectors.toMap(SystemInfoService.MessageEntry::key, m -> m));
        assertThat(messages.get("nav.system").ko()).isEqualTo("시스템 정보");
        assertThat(messages.get("nav.system").en()).isEqualTo("System info");
        assertThat(messages.get("nav.system").missingEn()).isFalse();
        assertThat(messages.values()).allSatisfy(m -> assertThat(m.ko() != null || m.en() != null).isTrue());
    }

    private static MockHttpServletRequest request(String userId) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.getSession(true).setAttribute(RequestContext.LOGIN_USER, userId);
        return request;
    }
}
