package com.example.xiper.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.xiper.access.domain.AccessLogSearch;
import com.example.xiper.access.mapper.AccessLogMapper;
import com.example.xiper.batch.domain.BatchStatus;
import com.example.xiper.batch.mapper.BatchExecutionMapper;
import com.example.xiper.common.grid.GridSort;
import com.example.xiper.common.sql.SqlLike;
import com.example.xiper.post.mapper.PostMapper;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.springframework.mock.env.MockEnvironment;

/**
 * Mapper XML 검사 (DB 불필요): XML 이 파싱되는지, 인터페이스 메서드마다 SQL 이 있는지, 동적 SQL 이 기대대로 만들어지는지.
 * 실제 SQL 실행·결과 매핑은 실서버에서 확인 (roadmap: Testcontainers).
 */
class MapperXmlTest {

    static Configuration config;

    @BeforeAll
    static void build() throws Exception {
        // 연결하지 않는 DataSource — 팩토리 생성(XML 파싱)에는 연결이 필요 없다
        SqlSessionFactory factory = new RootConfig().sqlSessionFactory(new SimpleDriverDataSource(),
                new MockEnvironment().withProperty("db.url", "jdbc:postgresql://localhost/board"));
        config = factory.getConfiguration();
    }

    @Test
    void 모든_Mapper_메서드에_SQL이_있다() {
        for (Class<?> mapper : List.of(PostMapper.class, AccessLogMapper.class, BatchExecutionMapper.class,
                com.example.xiper.common.file.AttachmentMapper.class, com.example.xiper.user.mapper.UserMapper.class)) {
            for (Method m : mapper.getDeclaredMethods()) {
                if (m.isDefault() || m.isSynthetic()) {
                    continue;
                }
                assertThat(config.hasStatement(mapper.getName() + "." + m.getName()))
                        .as("%s.%s 의 SQL (XML id) 없음", mapper.getSimpleName(), m.getName())
                        .isTrue();
            }
        }
    }

    @Test
    void 그리드_정렬은_XML_컬럼과_id_보조정렬() {
        String sql = sql("com.example.xiper.post.mapper.PostMapper.findGridPage", Map.of(
                "keyword", "",
                "sorts", List.of(new GridSort("author", "author", false), new GridSort("viewCount", "view_count", true)),
                "offset", 0, "limit", 20));
        assertThat(sql).contains("ORDER BY author DESC, view_count ASC, id DESC").doesNotContain("WHERE");

        String none = sql("com.example.xiper.post.mapper.PostMapper.findGridPage", Map.of(
                "keyword", "글", "sorts", List.of(), "offset", 0, "limit", 20));
        assertThat(none).contains("WHERE UPPER(title) LIKE UPPER(?) ESCAPE '\\' OR UPPER(content) LIKE UPPER(?) ESCAPE '\\'").contains("ORDER BY id DESC");
    }

    @Test
    void 검색_조건은_값이_있는_것만() {
        AccessLogSearch search = new AccessLogSearch();
        assertThat(sql("com.example.xiper.access.mapper.AccessLogMapper.count", Map.of("search", search)))
                .isEqualTo("SELECT count(*) FROM access_log");

        search.setUserId(" hong ");
        search.setStatusClass(5);
        search.setMinDurationMs(0L);
        BoundSql bound = bound("com.example.xiper.access.mapper.AccessLogMapper.count", Map.of("search", search));
        assertThat(flat(bound.getSql()))
                .isEqualTo("SELECT count(*) FROM access_log WHERE user_id = ? AND status BETWEEN ? * 100 AND ? * 100 + 99");
        assertThat(bound.getAdditionalParameter("userId")).isEqualTo("hong");

        Map<String, Object> batch = new HashMap<>();
        batch.put("jobName", null);
        batch.put("status", BatchStatus.FAILED);
        batch.put("offset", 0);
        batch.put("limit", 10);
        assertThat(sql("com.example.xiper.batch.mapper.BatchExecutionMapper.search", batch))
                .contains("FROM batch_execution WHERE status = ? ORDER BY");
    }

    /** Mapper XML 은 PostgreSQL·Oracle 12c 공용. 한쪽 전용 문법이 들어오면 여기서 잡는다. */
    @Test
    void 한쪽_DB_전용_문법을_쓰지_않는다() throws Exception {
        Pattern vendorOnly = Pattern.compile(
                "\\bILIKE\\b|\\bLIMIT\\s+#|\\bRETURNING\\b|\\bFILTER\\s*\\(|\\bDISTINCT\\s+ON\\b|\\bnow\\(\\)|::|\\bTRUE\\b|\\bFALSE\\b"
                        + "|\\bNVL\\(|\\bSYSDATE\\b|\\bROWNUM\\b|\\bDUAL\\b|resultType=\"map\"|LIKE\\s+(UPPER\\()?#\\{\\w+}\\)?(?!\\s*\\)?\\s*ESCAPE)",
                Pattern.CASE_INSENSITIVE);
        Resource[] files = new PathMatchingResourcePatternResolver().getResources("classpath*:mapper/**/*.xml");
        assertThat(files).isNotEmpty();
        for (Resource file : files) {
            String xml = file.getContentAsString(StandardCharsets.UTF_8)
                    .replaceAll("(?s)<!--.*?-->", "").replaceAll("useGeneratedKeys=\"true\"", "");
            assertThat(vendorOnly.matcher(xml).results().map(MatchResult::group).toList())
                    .as(file.getFilename()).isEmpty();
        }
    }

    @Test
    void LIKE_패턴은_와일드카드를_글자로() {
        assertThat(SqlLike.contains(" 50%_off\\ ")).isEqualTo("%50\\%\\_off\\\\%");
        assertThat(SqlLike.contains("  ")).isNull();
    }

    private static BoundSql bound(String id, Map<String, Object> params) {
        return config.getMappedStatement(id).getBoundSql(params);
    }

    private static String sql(String id, Map<String, Object> params) {
        return flat(bound(id, params).getSql());
    }

    private static String flat(String sql) {
        return sql.replaceAll("\\s+", " ").replace(" ,", ",").trim();
    }
}
