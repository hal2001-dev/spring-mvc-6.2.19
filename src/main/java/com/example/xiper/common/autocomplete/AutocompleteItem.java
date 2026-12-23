package com.example.xiper.common.autocomplete;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 자동완성 결과 한 줄.
 *
 * @param value  저장할 값 (예: 사용자 ID)
 * @param text   고른 뒤 입력칸에 보일 글자 (예: 이름)
 * @param fields 목록에 보일 수 있는 항목. 화면이 고른 것만 내려간다
 */
public record AutocompleteItem(String value, String text, Map<String, Object> fields) {

    public static AutocompleteItem of(Object value, String text) {
        return new AutocompleteItem(String.valueOf(value), text, new LinkedHashMap<>());
    }

    /** 항목 추가. null 은 빈 칸으로 보인다. */
    public AutocompleteItem with(String field, Object fieldValue) {
        fields.put(field, fieldValue);
        return this;
    }
}
