package com.example.xiper.common.grid;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.xiper.common.code.CodeService;
import com.example.xiper.common.exception.BusinessException;
import com.example.xiper.common.exception.ErrorCode;
import com.example.xiper.common.form.FormMetadata;
import com.example.xiper.common.paging.PageResult;
import com.example.xiper.post.domain.Post;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.GenericApplicationContext;

class GridServiceTest {

    /** 마지막 요청을 기억하는 가짜 제공자. */
    static class FakeProvider implements GridDataProvider {
        GridQuery lastQuery;
        Map<String, Object> lastChanges;
        final List<Post> rows = new ArrayList<>(List.of(
                new Post(7L, "제목<b>", "c", "홍길동", 12345, LocalDateTime.of(2026, 12, 1, 9, 5),
                        LocalDateTime.of(2026, 12, 1, 9, 5))));

        @Override
        public PageResult<?> fetch(GridQuery query) {
            lastQuery = query;
            return new PageResult<>(rows, query.page(), query.size(), 31);
        }

        @Override
        public Object update(String key, Map<String, Object> changes) {
            lastChanges = changes;
            return rows.get(0);
        }
    }

    private FakeProvider provider;
    private GridService service;

    @BeforeEach
    void setUp() {
        provider = new FakeProvider();
        GenericApplicationContext context = new GenericApplicationContext();
        context.registerBean("postGridProvider", GridDataProvider.class, () -> provider);
        context.registerBean(CodeService.class);
        context.refresh();
        service = new GridService(new GridRegistry(false), context, new FormMetadata(), new CodeService(),
                new org.springframework.context.support.StaticMessageSource());
        service.afterSingletonsInstantiated();   // provider·formatter 검사 통과
    }

    @Test
    void 메타는_XML과_폼검증을_합쳐서_내려주고_서버내부정보는_숨긴다() {
        GridService.GridMeta meta = service.meta("posts");

        assertThat(meta.sortMode()).isEqualTo("server");
        GridService.GridMeta.Column title = meta.columns().stream()
                .filter(c -> c.field().equals("title")).findFirst().orElseThrow();
        assertThat(title.required()).isTrue();            // PostForm @NotBlank
        assertThat(title.maxLength()).isEqualTo(200);     // PostForm @Size(max=200)
        assertThat(title.editor()).isEqualTo("text");
        assertThat(meta.toString()).doesNotContain("created_at", "NumberFormatter");
    }

    @Test
    void 서버정렬은_XML의_컬럼명으로_변환된다() {
        service.data("posts", 2, 20, List.of("createdAt,desc", "title,asc"), Map.of("keyword", "봄"));

        assertThat(provider.lastQuery.sorts()).containsExactly(
                new GridSort("createdAt", "created_at", false), new GridSort("title", "title", true));
        assertThat(provider.lastQuery.offset()).isEqualTo(20);
        assertThat(provider.lastQuery.param("keyword")).isEqualTo("봄");
    }

    @Test
    void 정렬조건이_없으면_기본정렬() {
        service.data("posts", 1, 10, List.of(), Map.of());
        assertThat(provider.lastQuery.sorts()).containsExactly(new GridSort("id", "id", false));
    }

    @Test
    void 정의되지_않은_필드나_SQL조각으로_정렬하면_거부() {
        for (String bad : List.of("content,asc", "id; DROP TABLE post,asc", "title,sideways")) {
            assertThatThrownBy(() -> service.data("posts", 1, 10, List.of(bad), Map.of()))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.GRID_INVALID_SORT));
        }
        assertThat(provider.lastQuery).isNull();     // DB 까지 가지 않음
    }

    @Test
    void 페이지크기는_상한으로_자른다() {
        service.data("posts", -5, 100000, List.of(), Map.of());
        assertThat(provider.lastQuery.page()).isEqualTo(1);
        assertThat(provider.lastQuery.size()).isEqualTo(100);
    }

    @Test
    void 출력변환_Class를_적용하고_응답은_Tabulator_규약() {
        GridService.GridPage page = service.data("posts", 1, 10, List.of(), Map.of());

        Map<String, Object> row = page.data().get(0);
        assertThat(row).containsEntry("id", 7L)
                .containsEntry("title", "제목<b>")              // escape 는 화면(textContent) 몫
                .containsEntry("viewCount", "12,345")
                .containsEntry("createdAt", "2026-12-01 09:05")
                .doesNotContainKey("content");                // XML 에 없는 컬럼은 내려가지 않음
        assertThat(page.lastPage()).isEqualTo(4);             // 31건 / 10
        assertThat(page.lastRow()).isEqualTo(31);
    }

    @Test
    void 수정은_editable_컬럼만() {
        service.update("posts", "7", Map.of("title", "새 제목"));
        assertThat(provider.lastChanges).containsEntry("title", "새 제목");

        assertThatThrownBy(() -> service.update("posts", "7", Map.of("viewCount", 0)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.GRID_FIELD_NOT_EDITABLE));
    }

    @Test
    void 없는_그리드는_404() {
        assertThatThrownBy(() -> service.meta("nope"))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.GRID_NOT_FOUND));
    }
}
