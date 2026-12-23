package com.example.board.common.sql;

/**
 * LIKE 검색 패턴. 사용자가 입력한 %, _ 를 와일드카드가 아닌 글자로 검색되게 이스케이프한다 (PostgreSQL 기본 escape = \).
 *
 * <p>Mapper XML 에서 OGNL 정적 호출로 쓴다 — 패턴 만드는 규칙을 한곳에 둔다:
 * <pre>{@code
 * <bind name="pattern" value="@com.example.board.common.sql.SqlLike@contains(keyword)"/>
 * ... WHERE title ILIKE #{pattern}
 * }</pre>
 */
public final class SqlLike {

    private SqlLike() {
    }

    /** "부분 일치" 패턴: 앞뒤 공백 제거 후 %값%. null·빈 값이면 null (조건을 붙이지 않는 쪽에서 걸러야 한다). */
    public static String contains(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        return "%" + escape(keyword.trim()) + "%";
    }

    public static String escape(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
