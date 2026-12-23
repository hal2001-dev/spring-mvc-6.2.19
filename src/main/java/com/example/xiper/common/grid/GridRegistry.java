package com.example.xiper.common.grid;

import com.example.xiper.common.exception.BusinessException;
import com.example.xiper.common.exception.ErrorCode;
import java.io.IOException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

/**
 * classpath:grids/*.xml 을 읽어 보관한다. 기동 시 전부 읽고 검증하므로 잘못된 정의는 기동 실패.
 * grid.reload=true(개발용)면 요청마다 다시 읽어서 XML 수정이 재기동 없이 반영된다.
 */
@Component
public class GridRegistry {

    private static final Logger log = LoggerFactory.getLogger(GridRegistry.class);
    private static final String LOCATION = "classpath*:grids/*.xml";

    private final GridDefinitionLoader loader = new GridDefinitionLoader();
    private final boolean reload;
    private volatile Map<String, GridDefinition> grids;

    public GridRegistry(@Value("${grid.reload:false}") boolean reload) {
        this.reload = reload;
        this.grids = loadAll();
        log.info("그리드 정의 {}개 로드: {}", grids.size(), grids.keySet());
    }

    public GridDefinition get(String id) {
        if (reload) {
            grids = loadAll();
        }
        GridDefinition grid = grids.get(id);
        if (grid == null) {
            throw new BusinessException(ErrorCode.GRID_NOT_FOUND, "grid id=" + id + " 정의 없음");
        }
        return grid;
    }

    public Collection<GridDefinition> all() {
        return grids.values();
    }

    private Map<String, GridDefinition> loadAll() {
        try {
            Resource[] resources = new PathMatchingResourcePatternResolver().getResources(LOCATION);
            Map<String, GridDefinition> loaded = new LinkedHashMap<>();
            for (Resource resource : resources) {
                GridDefinition grid = loader.load(resource);
                GridDefinition previous = loaded.put(grid.id(), grid);
                if (previous != null) {
                    throw new IllegalStateException("그리드 id 중복: " + grid.id()
                            + " (" + previous.source() + ", " + grid.source() + ")");
                }
            }
            return Map.copyOf(loaded);
        } catch (IOException e) {
            throw new IllegalStateException("그리드 정의 목록을 읽을 수 없음: " + LOCATION, e);
        }
    }
}
