package com.example.xiper.common.autocomplete;

import com.example.xiper.common.RequestContext;
import com.example.xiper.common.service.ServiceId;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;

/**
 * 공통 자동완성 API. 검색 대상은 {@link AutocompleteSource} 빈으로 추가한다.
 * <pre>GET /actions/{serviceId}/api/autocomplete/{sourceId}?q=홍&amp;fields=userName,deptName&amp;limit=10</pre>
 */
@RestController
@ServiceId(ServiceId.FROM_PATH)
public class AutocompleteApiController {

    private final AutocompleteService service;

    public AutocompleteApiController(AutocompleteService service) {
        this.service = service;
    }

    @GetMapping("/actions/{serviceId}/api/autocomplete/{sourceId}")
    public AutocompleteService.Result search(
            @PathVariable String serviceId, @PathVariable String sourceId,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") List<String> fields,
            @RequestParam(defaultValue = "10") int limit,
            @SessionAttribute(name = RequestContext.LOGIN_USER, required = false) String userId) {
        return service.search(serviceId, userId, sourceId, q, fields, limit);
    }
}
