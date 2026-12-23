package com.example.xiper.common.grid;

import java.util.Map;

/**
 * 그리드 컬럼 정의 (grids/*.xml 의 &lt;column&gt;).
 *
 * @param sortColumn 정렬에 쓰는 DB 컬럼 (화면에는 내려 주지 않음, SQL 화이트리스트)
 * @param formatter  출력 변환 Class 이름 (화면에는 내려 주지 않음)
 * @param params     출력 변환 Class 에 넘길 &lt;param&gt; 값
 */
public record GridColumn(
        String field,
        String title,
        String titleKey,
        Integer width,
        Integer minWidth,
        String align,
        boolean visible,
        boolean sortable,
        String sortColumn,
        boolean editable,
        String editor,
        Boolean required,
        Integer maxLength,
        String codeGroup,
        String formatter,
        Map<String, String> params,
        String link) {
}
