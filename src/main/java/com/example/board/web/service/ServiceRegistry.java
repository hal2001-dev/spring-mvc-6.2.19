package com.example.board.web.service;

import com.example.board.common.service.ServiceId;
import com.example.board.common.service.ServicePaths;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * 서비스 목록 = {@link ServiceId} 가 붙은 컨트롤러에서 모은다 (따로 등록 파일 없음).
 *
 * <p>기동 시 URL 규칙을 검사하고 어기면 <b>기동 실패</b> — 규칙이 문서가 아니라 코드로 지켜지게:
 * <ul>
 *   <li>{@code @ServiceId("x")} 컨트롤러의 모든 주소는 /actions/x 또는 /actions/x/… </li>
 *   <li>/actions/… 주소를 가진 컨트롤러에는 {@code @ServiceId} 필수</li>
 *   <li>서비스 ID 형식: 소문자로 시작, 소문자·숫자·하이픈</li>
 *   <li>{@code @ServiceId(FROM_PATH)} 공통 컨트롤러는 /actions/{serviceId}/… </li>
 * </ul>
 */
public class ServiceRegistry implements SmartInitializingSingleton, ApplicationContextAware {

    /** 서비스 하나: id, 주소 목록, 컨트롤러 이름. */
    public record ServiceInfo(String id, List<String> patterns, Set<String> controllers) {
    }

    private ApplicationContext context;
    private volatile Map<String, ServiceInfo> services = Map.of();
    private volatile List<String> sharedPatterns = List.of();

    @Override
    public void setApplicationContext(ApplicationContext context) {
        this.context = context;
    }

    /** 모든 빈이 만들어진 뒤 (= 주소 매핑이 끝난 뒤) 한 번. MVC 설정과 순환 참조가 생기지 않게 여기서 찾는다. */
    @Override
    public void afterSingletonsInstantiated() {
        build(context.getBean("requestMappingHandlerMapping", RequestMappingHandlerMapping.class).getHandlerMethods());
    }

    void build(Map<RequestMappingInfo, HandlerMethod> handlers) {
        Map<String, Set<String>> patterns = new TreeMap<>();
        Map<String, Set<String>> controllers = new TreeMap<>();
        List<String> shared = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        handlers.forEach((info, method) -> {
            Class<?> type = method.getBeanType();
            ServiceId annotation = AnnotatedElementUtils.findMergedAnnotation(type, ServiceId.class);
            for (String pattern : info.getPatternValues()) {
                boolean actions = pattern.startsWith(ServicePaths.PREFIX);
                if (annotation == null) {
                    if (actions) {
                        errors.add(type.getSimpleName() + " 의 " + pattern + " — /actions/ 주소에는 @ServiceId 가 필요합니다");
                    }
                    continue;
                }
                String id = annotation.value();
                if (id.equals(ServiceId.FROM_PATH)) {
                    if (!pattern.startsWith(ServicePaths.PREFIX + ServiceId.FROM_PATH + "/")) {
                        errors.add(type.getSimpleName() + " 의 " + pattern + " — @ServiceId(FROM_PATH) 는 /actions/{serviceId}/… 여야 합니다");
                    }
                    shared.add(pattern);
                    continue;
                }
                if (!ServicePaths.ID.matcher(id).matches()) {
                    errors.add(type.getSimpleName() + " — 서비스 ID '" + id + "' 형식 오류 (소문자로 시작, 소문자·숫자·하이픈)");
                    continue;
                }
                String base = ServicePaths.PREFIX + id;
                if (!pattern.equals(base) && !pattern.startsWith(base + "/")) {
                    errors.add(type.getSimpleName() + " 의 " + pattern + " — @ServiceId(\"" + id + "\") 는 " + base + "/… 여야 합니다");
                    continue;
                }
                patterns.computeIfAbsent(id, k -> new TreeSet<>()).add(pattern);   // GET·POST 같은 주소는 한 번
                controllers.computeIfAbsent(id, k -> new TreeSet<>()).add(type.getSimpleName());
            }
        });
        if (!errors.isEmpty()) {
            throw new IllegalStateException("URL 규칙 위반 ({contextRoot}/actions/{서비스ID}/...):\n  - "
                    + String.join("\n  - ", errors));
        }
        Map<String, ServiceInfo> result = new TreeMap<>();
        patterns.forEach((id, set) -> result.put(id, new ServiceInfo(id, List.copyOf(set), Set.copyOf(controllers.get(id)))));
        this.services = Collections.unmodifiableMap(result);
        this.sharedPatterns = List.copyOf(new TreeSet<>(shared));
    }

    public boolean contains(String serviceId) {
        return services.containsKey(serviceId);
    }

    public Collection<ServiceInfo> all() {
        return services.values();
    }

    /** 모든 서비스가 함께 쓰는 공통 주소 (/actions/{serviceId}/api/grids/…). */
    public List<String> sharedPatterns() {
        return sharedPatterns;
    }
}
