package com.example.board.web.api;

import com.example.board.common.service.ServiceId;
import com.example.board.exception.ErrorCode;
import com.example.board.exception.BusinessException;
import com.example.board.grid.GridRegistry;
import com.example.board.grid.GridService;
import com.example.board.grid.GridService.GridMeta;
import com.example.board.grid.GridService.GridPage;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 공통 그리드 API. 그리드마다 컨트롤러를 만들지 않고 grids/{id}.xml + GridDataProvider 만 추가한다.
 * <pre>
 * GET   /actions/{serviceId}/api/grids/{id}/meta                         컬럼 정의 (XML → JSON)
 * GET   /actions/{serviceId}/api/grids/{id}/data?page=1&size=10&sort=title,asc&sort=id,desc&keyword=…
 * PATCH /actions/{serviceId}/api/grids/{id}/rows/{key}   {"title":"새 제목"}   셀 수정 (editable 컬럼만)
 * </pre>
 */
@RestController
@ServiceId(ServiceId.FROM_PATH)
@RequestMapping("/actions/{serviceId}/api/grids/{gridId}")
public class GridApiController {

    private static final Set<String> RESERVED = Set.of("page", "size", "sort");

    private final GridService gridService;

    private final GridRegistry gridRegistry;

    public GridApiController(GridService gridService, GridRegistry gridRegistry) {
        this.gridService = gridService;
        this.gridRegistry = gridRegistry;
    }

    /**
     * 그리드는 XML 의 service 속성에 적힌 서비스 주소로만 열린다 — 다른 서비스 권한으로 남의 그리드 데이터를 받지 못하게.
     * 맞지 않으면 "없는 그리드" 와 같은 404 (존재 여부를 알리지 않음).
     */
    private void checkService(String serviceId, String gridId) {
        if (!serviceId.equals(gridRegistry.get(gridId).service())) {
            throw new BusinessException(ErrorCode.GRID_NOT_FOUND, "그리드 " + gridId + " 는 서비스 " + serviceId + " 소속이 아님");
        }
    }

    @GetMapping("/meta")
    public GridMeta meta(@PathVariable String serviceId, @PathVariable String gridId) {
        checkService(serviceId, gridId);
        return gridService.meta(gridId);
    }

    @GetMapping("/data")
    public GridPage data(@PathVariable String serviceId, @PathVariable String gridId,
                         @RequestParam(defaultValue = "1") int page,
                         @RequestParam(defaultValue = "0") int size,
                         @RequestParam MultiValueMap<String, String> all) {
        checkService(serviceId, gridId);
        Map<String, String> params = new LinkedHashMap<>();
        all.forEach((name, values) -> {
            if (!RESERVED.contains(name) && !values.isEmpty()) {
                params.put(name, values.get(0));
            }
        });
        // @RequestParam List<String> 으로 받으면 sort=title,asc 한 개가 쉼표로 쪼개져 ["title","asc"] 가 된다.
        // 원본 값을 그대로 쓴다.
        List<String> sort = all.getOrDefault("sort", List.of());
        return gridService.data(gridId, page, size, sort, params);
    }

    @PatchMapping("/rows/{key}")
    public Map<String, Object> update(@PathVariable String serviceId, @PathVariable String gridId, @PathVariable String key,
                                      @RequestBody Map<String, Object> changes) {
        checkService(serviceId, gridId);
        return gridService.update(gridId, key, changes);
    }
}
