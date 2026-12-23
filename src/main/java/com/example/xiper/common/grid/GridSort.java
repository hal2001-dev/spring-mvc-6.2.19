package com.example.xiper.common.grid;

/** 정렬 조건. field 는 화면 필드명, column 은 XML 에서 허용된 DB 컬럼. */
public record GridSort(String field, String column, boolean ascending) {

    public String direction() {
        return ascending ? "asc" : "desc";
    }
}
