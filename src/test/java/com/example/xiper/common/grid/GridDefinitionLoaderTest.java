package com.example.xiper.common.grid;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;

class GridDefinitionLoaderTest {

    private final GridDefinitionLoader loader = new GridDefinitionLoader();

    private GridDefinition load(String columns, String gridAttrs) {
        String xml = "<grid id=\"t\" title=\"테스트\" provider=\"p\" service=\"t-svc\" " + gridAttrs + ">" + columns + "</grid>";
        return loader.load(new ByteArrayResource(xml.getBytes(StandardCharsets.UTF_8), "test.xml"));
    }

    @Test
    void 게시글_그리드_정의를_읽는다() {
        GridDefinition grid = loader.load(new ClassPathResource("grids/posts.xml"));

        assertThat(grid.id()).isEqualTo("posts");
        assertThat(grid.sortMode()).isEqualTo(GridDefinition.SortMode.SERVER);
        assertThat(grid.pageSizes()).containsExactly(10, 20, 50);
        assertThat(grid.defaultSort()).containsExactly(new GridSort("id", "id", false));
        GridColumn created = grid.column("createdAt").orElseThrow();
        assertThat(created.sortColumn()).isEqualTo("created_at");   // camelCase → snake_case
        assertThat(created.params()).containsEntry("pattern", "yyyy-MM-dd HH:mm");
        assertThat(grid.column("title").orElseThrow().editable()).isTrue();
    }

    @Test
    void 스키마에_없는_속성은_줄번호와_함께_실패() {
        assertThatThrownBy(() -> load("<column field=\"a\" title=\"A\" sortabel=\"true\"/>", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("sortabel");
    }

    @Test
    void 정렬_컬럼에_SQL을_넣으면_스키마에서_거부() {
        assertThatThrownBy(() -> load(
                "<column field=\"a\" title=\"A\" sortable=\"true\" sortColumn=\"a; DROP TABLE post\"/>", ""))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 정렬_불가_컬럼을_기본정렬로_쓰면_실패() {
        assertThatThrownBy(() -> load("<column field=\"a\" title=\"A\"/>", "defaultSort=\"a desc\""))
                .hasMessageContaining("sortable");
    }

    @Test
    void 수정가능_컬럼에_출력변환은_금지() {
        assertThatThrownBy(() -> load(
                "<column field=\"a\" title=\"A\" editable=\"true\" formatter=\"x.Y\"/>", ""))
                .hasMessageContaining("formatter");
    }

    @Test
    void 외부_링크는_금지() {
        assertThatThrownBy(() -> load("<column field=\"a\" title=\"A\" link=\"//evil.example/{a}\"/>", ""))
                .hasMessageContaining("link");
    }

    @Test
    void DOCTYPE_외부엔티티는_거부() {
        String xml = "<?xml version=\"1.0\"?><!DOCTYPE grid [<!ENTITY x SYSTEM \"file:///etc/passwd\">]>"
                + "<grid id=\"t\" title=\"&x;\" provider=\"p\" service=\"t-svc\"><column field=\"a\" title=\"A\"/></grid>";
        assertThatThrownBy(() -> loader.load(new ByteArrayResource(xml.getBytes(StandardCharsets.UTF_8))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DOCTYPE");
    }
}
