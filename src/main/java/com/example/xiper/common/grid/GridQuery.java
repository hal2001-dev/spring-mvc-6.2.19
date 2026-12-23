package com.example.xiper.common.grid;

import java.util.List;
import java.util.Map;

/**
 * 그리드 데이터 요청. 정렬은 XML 에서 sortable="true" 인 컬럼만 들어오며 column 은 SQL 에 그대로 써도 되는 값이다.
 *
 * @param page   1부터
 * @param params page·size·sort 를 뺀 나머지 요청 파라미터 (검색 조건)
 */
public record GridQuery(int page, int size, List<GridSort> sorts, Map<String, String> params) {

    public int offset() {
        return (page - 1) * size;
    }

    public String param(String name) {
        return params.getOrDefault(name, "");
    }
}
