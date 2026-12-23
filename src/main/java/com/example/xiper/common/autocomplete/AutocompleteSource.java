package com.example.xiper.common.autocomplete;

import java.util.List;

/**
 * 자동완성 검색 대상. 구현해서 빈으로 등록하면 화면에서 {@code data-source="id"} 로 쓴다 (컨트롤러는 만들지 않는다).
 * <pre>
 * &#64;Component
 * public class DeptAutocompleteSource implements AutocompleteSource {
 *     public String id() { return "depts"; }
 *     public List&lt;String&gt; fields() { return List.of("deptName", "managerName"); }
 *     public List&lt;AutocompleteItem&gt; search(String keyword, int limit) {
 *         return deptService.search(keyword, limit).stream()
 *                 .map(d -&gt; AutocompleteItem.of(d.id(), d.name()).with("deptName", d.name()).with("managerName", d.manager()))
 *                 .toList();
 *     }
 * }
 * </pre>
 * 항목 제목은 messages 의 {@code autocomplete.{id}.{항목}}.
 */
public interface AutocompleteSource {

    /** 주소에 쓰는 이름 (소문자·숫자·하이픈). */
    String id();

    /**
     * 화면이 고를 수 있는 항목. 여기 없는 항목은 요청해도 주지 않으므로 내보내면 안 되는 값은 넣지 않는다.
     * 화면이 고르지 않으면 이 순서로 전부 보인다.
     */
    List<String> fields();

    /**
     * @param keyword 앞뒤 공백을 뺀 검색어 (비어 있지 않음)
     * @param limit   최대 건수. SQL 에서 이만큼만 읽는다
     */
    List<AutocompleteItem> search(String keyword, int limit);

    /** 이 화면(서비스)에서 이 사용자가 검색해도 되는지. 기본은 화면에 들어올 수 있으면 허용. */
    default boolean allows(String serviceId, String userId) {
        return true;
    }
}
