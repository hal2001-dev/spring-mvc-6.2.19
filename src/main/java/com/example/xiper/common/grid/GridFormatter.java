package com.example.xiper.common.grid;

import java.util.Map;

/**
 * 출력 변환 Class. XML 의 formatter 속성에 구현 클래스 이름(FQCN)을 적는다.
 * <pre>
 * &lt;column field="createdAt" title="작성일" formatter="com.example.xiper.common.grid.format.DateTimeFormatter"&gt;
 *     &lt;param name="pattern" value="yyyy-MM-dd"/&gt;
 * &lt;/column&gt;
 * </pre>
 * 인스턴스는 Spring 이 만든다 (생성자 주입 가능, 그리드 간 공유되는 싱글톤처럼 재사용).
 * 상태를 가지지 말 것.
 */
public interface GridFormatter {

    /**
     * @param value  셀 원본 값 (null 가능)
     * @param row    행 객체 (다른 필드를 참고할 때)
     * @param params XML &lt;param&gt; 값
     * @return 화면에 보낼 값 (보통 문자열). 화면에서 escape 되어 출력된다.
     */
    Object format(Object value, Object row, Map<String, String> params);
}
