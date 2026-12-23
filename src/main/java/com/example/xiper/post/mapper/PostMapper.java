package com.example.xiper.post.mapper;

import com.example.xiper.common.grid.GridSort;
import com.example.xiper.common.sql.GeneratedKey;
import com.example.xiper.post.domain.Post;
import com.example.xiper.post.domain.PostForm;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * post 테이블. SQL 은 resources/mapper/PostMapper.xml (namespace = 이 인터페이스 이름, id = 메서드 이름).
 *
 * <p>규칙 (사내 표준)
 * <ul>
 *   <li>파라미터는 모두 {@code @Param} 으로 이름을 붙인다 — XML 의 #{이름} 과 1:1</li>
 *   <li>값은 {@code #{}} (바인딩). {@code ${}} (문자열 치환)는 서버가 정한 값(그리드 XML 의 정렬 컬럼)에만</li>
 *   <li>결과가 0~1건이면 {@code Optional}</li>
 * </ul>
 */
@Mapper
public interface PostMapper {

    List<Post> findPage(@Param("keyword") String keyword, @Param("offset") int offset, @Param("limit") int limit);

    /**
     * 그리드용 페이지 조회 — 서버 정렬.
     * sorts 의 column 은 grids/*.xml 에 sortable 로 선언된 컬럼명만 들어온다 (GridService 가 검사).
     * 같은 값이 많은 컬럼으로 정렬해도 페이지 경계가 흔들리지 않게 XML 에서 마지막에 id 를 붙인다.
     */
    List<Post> findGridPage(@Param("keyword") String keyword, @Param("sorts") List<GridSort> sorts,
                            @Param("offset") int offset, @Param("limit") int limit);

    long count(@Param("keyword") String keyword);

    Optional<Post> findById(@Param("id") long id);

    /** 등록 후 생성된 id. */
    default long insert(PostForm form) {
        GeneratedKey key = new GeneratedKey();
        insertRow(form, key);
        return key.getId();
    }

    /** {@link #insert} 의 SQL. 생성된 id 는 key 에 담긴다. */
    int insertRow(@Param("form") PostForm form, @Param("key") GeneratedKey key);

    int update(@Param("id") long id, @Param("form") PostForm form);

    int delete(@Param("id") long id);

    int increaseViewCount(@Param("id") long id);

    /** 배치용 통계: total, today, views. */
    Map<String, Object> statistics(@Param("today") LocalDateTime today);
}
