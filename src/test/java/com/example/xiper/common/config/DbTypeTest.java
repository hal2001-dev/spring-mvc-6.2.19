package com.example.xiper.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.type.JdbcType;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.mock.env.MockEnvironment;

/** DB 종류 선택과 Oracle 기동 스크립트 (DB 불필요 — 실제 Oracle 에서의 실행은 확인하지 않는다). */
class DbTypeTest {

    @Test
    void url_로_종류를_정한다() {
        assertThat(DbType.fromUrl("jdbc:postgresql://127.0.0.1:5439/board")).isEqualTo(DbType.POSTGRESQL);
        assertThat(DbType.fromUrl("jdbc:oracle:thin:@//db:1521/ORCLPDB1")).isEqualTo(DbType.ORACLE);
        assertThatThrownBy(() -> DbType.fromUrl("jdbc:mysql://u:secret@db/board"))
                .isInstanceOf(IllegalStateException.class).hasMessageNotContaining("secret");
    }

    @Test
    void Oracle_이면_null_바인딩_타입을_바꾼다() throws Exception {
        Configuration oracle = configuration("jdbc:oracle:thin:@//db:1521/ORCLPDB1");
        assertThat(oracle.getJdbcTypeForNull()).isEqualTo(JdbcType.NULL);
        assertThat(oracle.getDatabaseId()).isEqualTo("oracle");
        assertThat(configuration("jdbc:postgresql://db/board").getJdbcTypeForNull()).isEqualTo(JdbcType.OTHER);
    }

    @Test
    void Oracle_스크립트는_블록_단위로_나뉜다() throws Exception {
        List<String> schema = statements("schema.sql");
        assertThat(schema).hasSize(16)   // 테이블 5 + 컬럼 추가 1 + 인덱스 10
                .allSatisfy(sql -> assertThat(sql).startsWith("BEGIN").endsWith("END;"));
        assertThat(statements("data.sql")).satisfiesExactly(
                post -> assertThat(post).startsWith("INSERT INTO post").endsWith("FROM post)"),
                user -> assertThat(user).endsWith("FROM app_user)"));
    }

    @Test
    void 두_스키마의_테이블과_컬럼이_같고_이름은_30자_이하() throws Exception {
        TreeSet<String> oracle = columns(DbType.ORACLE);
        assertThat(oracle).hasSize(7 + 16 + 19 + 9 + 6).isEqualTo(columns(DbType.POSTGRESQL));

        String ddl = DbType.ORACLE.script("schema.sql").getContentAsString(StandardCharsets.UTF_8);
        assertThat(Pattern.compile("\\b[a-z_]{31,}\\b").matcher(ddl).find()).isFalse();   // 12.1 제한
    }

    private static Configuration configuration(String url) throws Exception {
        return new RootConfig().sqlSessionFactory(new SimpleDriverDataSource(),
                new MockEnvironment().withProperty("db.url", url)).getConfiguration();
    }

    /** RootConfig 와 같은 방식으로 스크립트를 돌려 JDBC 로 넘어가는 문장을 모은다. */
    private static List<String> statements(String file) throws Exception {
        Connection connection = mock(Connection.class);
        Statement statement = mock(Statement.class);
        when(connection.createStatement()).thenReturn(statement);
        when(statement.getUpdateCount()).thenReturn(-1);   // JDBC 규약의 "결과 더 없음" (mock 기본값 0 이면 무한 반복)
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator(DbType.ORACLE.script(file));
        populator.setSqlScriptEncoding("UTF-8");
        populator.setSeparator(DbType.ORACLE.scriptSeparator());
        populator.populate(connection);
        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(statement, atLeastOnce()).execute(sql.capture());
        return sql.getAllValues().stream().map(String::trim).toList();
    }

    private static TreeSet<String> columns(DbType type) throws Exception {
        String ddl = type.script("schema.sql").getContentAsString(StandardCharsets.UTF_8);
        TreeSet<String> result = new TreeSet<>();
        for (MatchResult table : Pattern.compile("(?s)CREATE TABLE (?:IF NOT EXISTS )?(\\w+) \\((.*?)\\n\\s*\\)")
                .matcher(ddl).results().toList()) {
            for (String line : table.group(2).strip().split("\\R")) {
                result.add((table.group(1) + "." + line.strip().split("\\s+")[0]).toLowerCase(Locale.ROOT));
            }
        }
        return result;
    }
}
