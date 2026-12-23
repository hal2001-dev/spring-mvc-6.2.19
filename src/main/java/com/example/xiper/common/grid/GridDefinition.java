package com.example.xiper.common.grid;

import java.util.List;
import java.util.Optional;

/** 그리드 정의 (grids/{id}.xml 한 개). GridDefinitionLoader 가 만든다. */
public record GridDefinition(
        String id,
        String title,
        String titleKey,
        String provider,
        /** 이 그리드를 쓰는 서비스 ID (/actions/{service}/api/grids/{id}). */
        String service,
        String rowKey,
        int pageSize,
        List<Integer> pageSizes,
        SortMode sortMode,
        List<GridSort> defaultSort,
        String formClass,
        List<GridColumn> columns,
        String source) {

    /** 정렬 실행 위치. */
    public enum SortMode {
        /** 서버 ORDER BY — 전체 데이터 기준. */
        SERVER,
        /** 브라우저 — 받은 페이지 안에서만. */
        CLIENT
    }

    /** 한 번에 요청할 수 있는 최대 행 수 (화면 선택지 중 최댓값, 최소 100). */
    public int maxPageSize() {
        return Math.max(100, pageSizes.stream().mapToInt(Integer::intValue).max().orElse(pageSize));
    }

    public Optional<GridColumn> column(String field) {
        return columns.stream().filter(c -> c.field().equals(field)).findFirst();
    }
}
