package com.example.xiper.common.grid;

import com.example.xiper.common.exception.BusinessException;
import com.example.xiper.common.exception.ErrorCode;
import com.example.xiper.common.paging.PageResult;
import java.util.Map;

/**
 * 그리드 데이터 제공자. 구현체를 Spring 빈으로 등록하고 XML 의 provider 에 빈 이름을 적는다.
 * 행 객체는 record·getter 클래스·Map 모두 가능 (컬럼 field 이름으로 값을 읽는다).
 */
public interface GridDataProvider {

    /** 페이지 조회. 정렬은 query.sorts() 를 순서대로 ORDER BY 에 쓴다. */
    PageResult<?> fetch(GridQuery query);

    /**
     * 셀 수정. changes 에는 XML 에서 editable="true" 인 필드만 들어온다.
     * 검증 실패는 BindException(필드 오류) 또는 BusinessException 으로 던진다.
     *
     * @return 수정 후 행 (화면 갱신용)
     */
    default Object update(String key, Map<String, Object> changes) {
        throw new BusinessException(ErrorCode.GRID_FIELD_NOT_EDITABLE, "수정을 지원하지 않는 그리드");
    }
}
