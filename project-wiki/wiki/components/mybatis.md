# 데이터 접근 (MyBatis Mapper)

**상태**: active
**마지막 업데이트**: 2026-12-22
**관련 페이지**: [paging.md](paging.md), [grid.md](grid.md), [../onboarding/new-screen.md](../onboarding/new-screen.md), ADR-018

## 요약
SQL 은 **`src/main/resources/mapper/{이름}Mapper.xml`**, 호출은 **`@Mapper` 인터페이스**. MyBatis 3.5.19 + mybatis-spring 3.0.6 (Spring 6.2.19 와 검증된 조합, Boot starter 없이 `RootConfig` 에서 직접 구성).
트랜잭션은 Spring `@Transactional` 이 관리한다 — SqlSession 을 직접 열거나 commit 하지 않는다.

| Mapper | XML | 테이블 |
|---|---|---|
| `mapper/PostMapper` | `mapper/PostMapper.xml` | post (게시판·그리드·통계 배치) |
| `access/AccessLogMapper` | `mapper/AccessLogMapper.xml` | access_log |
| `batch/BatchExecutionMapper` | `mapper/BatchExecutionMapper.xml` | batch_execution |

## 빠른 시작
```java
@Mapper                                   // 이 어노테이션이 있는 인터페이스만 Mapper 빈이 된다 (@MapperScan annotationClass)
public interface MemberMapper {
    List<Member> findPage(@Param("keyword") String keyword, @Param("offset") int offset, @Param("limit") int limit);
    long count(@Param("keyword") String keyword);
    Optional<Member> findById(@Param("id") long id);
    long insert(@Param("form") MemberForm form);          // 생성 id
    int update(@Param("id") long id, @Param("form") MemberForm form);
}
```
```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE mapper PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN" "https://mybatis.org/dtd/mybatis-3-mapper.dtd">
<mapper namespace="com.example.board.mapper.MemberMapper">   <!-- = 인터페이스 전체 이름 -->

    <sql id="columns">id, name, region, created_at</sql>

    <sql id="searchWhere">
        <where>
            <if test="keyword != null and keyword.trim() != ''">
                <bind name="pattern" value="@com.example.board.common.sql.SqlLike@contains(keyword)"/>
                AND name ILIKE #{pattern}
            </if>
        </where>
    </sql>

    <select id="findPage" resultType="com.example.board.domain.Member">   <!-- domain 패키지는 resultType="Member" 도 가능 -->
        SELECT <include refid="columns"/> FROM member
        <include refid="searchWhere"/>
         ORDER BY id DESC
         LIMIT #{limit} OFFSET #{offset}
    </select>

    <select id="count" resultType="long">
        SELECT count(*) FROM member <include refid="searchWhere"/>
    </select>

    <select id="findById" resultType="Member">
        SELECT <include refid="columns"/> FROM member WHERE id = #{id}
    </select>

    <!-- 생성 id: PostgreSQL RETURNING 을 select 로 (flushCache 로 1차 캐시 비움) -->
    <select id="insert" resultType="long" flushCache="true">
        INSERT INTO member (name, region) VALUES (#{form.name}, #{form.region}) RETURNING id
    </select>

    <update id="update">
        UPDATE member SET name = #{form.name}, region = #{form.region} WHERE id = #{id}
    </update>
</mapper>
```
서비스는 지금까지처럼 생성자 주입: `public MemberService(MemberMapper memberMapper)`.

## 규칙 (사내 표준)
| 규칙 | 이유 |
|---|---|
| 파라미터는 모두 `@Param("이름")` | XML `#{이름}` 과 1:1. 파라미터 1개일 때 MyBatis 의 이름 해석 차이를 없앤다 |
| 값은 **`#{}`** (PreparedStatement 바인딩) | SQL 주입 방지 |
| **`${}`** (문자열 치환)는 서버가 정한 값에만 — 지금은 그리드 정렬 컬럼(`GridSort.column()`)뿐 | 사용자 입력을 `${}` 에 넣으면 SQL 주입 |
| 동적 조건은 `<where>` + `<if>` ... `AND 조건` | 첫 AND 자동 제거, 조건 없으면 WHERE 생략 |
| LIKE 는 `SqlLike.contains()` 를 `<bind>` 로 | `%`·`_` 를 글자로 검색 (사용자가 `50%` 검색) |
| 0~1건 조회는 `Optional<T>` | null 처리 강제 |
| 결과는 record 로 (`resultType`) | 컬럼 snake_case → 생성자 인자 camelCase 자동 (`mapUnderscoreToCamelCase` + `argNameBasedConstructorAutoMapping`). **record 의 모든 인자에 해당하는 컬럼을 SELECT** |
| `SELECT *` 금지, `<sql id="columns">` | 컬럼 추가 시 record 매핑 깨짐 방지. 매핑할 곳 없는 컬럼은 경고 로그 (`AutoMappingUnknownColumnBehavior.WARNING`) |
| XML 에서 `<` `>` 는 `&lt;` `&gt;`, OGNL 비교는 `gt` `gte` `lt` `lte` | XML 파싱 |
| 생성 id 는 `INSERT … RETURNING id` + `<select resultType="long" flushCache="true">` | 폼 객체에 id 필드를 만들지 않아도 된다 |

### 그리드 정렬 (`${}` 를 쓰는 유일한 곳)
```xml
ORDER BY
<foreach collection="sorts" item="s" separator=", " close=", ">
    ${s.column()} <choose><when test="s.ascending()">ASC</when><otherwise>DESC</otherwise></choose>
</foreach>
    id DESC
```
`s.column()` 은 grids/*.xml 의 `sortColumn`(또는 field → snake_case). 사용자가 보낸 정렬 필드는 `GridService` 가 sortable 목록과 대조한 뒤에만 GridSort 가 된다 ([grid.md](grid.md)).
record 는 OGNL 에서 `s.column()` 처럼 **메서드 호출**로 쓴다 (`s.column` 은 getter 가 없어 안 됨).

## 설정 (RootConfig#sqlSessionFactory)
| 항목 | 값 |
|---|---|
| Mapper XML 위치 | `classpath*:mapper/**/*.xml` |
| 별칭 | `com.example.board.domain` (그 외는 전체 이름, 중첩 record 는 `AccessStats$Overview`) |
| 문장 타임아웃 | `db.statement-timeout-seconds` (기본 30) |
| fetch size | `db.fetch-size` (기본 500) |
| Mapper 스캔 | `@MapperScan(basePackages = "com.example.board", annotationClass = Mapper.class)` |

## SQL 로그
로거 이름 = `Mapper 이름.메서드` (`com.example.board.mapper.PostMapper.findPage`). `logback.xml`:
- DEBUG = SQL + 바인딩 값, TRACE = 결과 행까지
- **바인딩 값에 사용자 ID·IP 가 찍힌다 → 운영은 INFO 이상**
- `AccessLogMapper` 는 요청마다 실행돼 개발에서도 INFO
등록된 SQL 목록은 시스템 정보 화면 "그리드 · SQL" 탭 ([system-info.md](system-info.md)).

## 주의
- 인터페이스에 메서드를 추가하고 XML id 를 빠뜨리면 **호출할 때** `BindingException` → `MapperXmlTest` 가 빌드에서 잡는다 (모든 메서드에 SQL 이 있는지 검사)
- record 에 컴포넌트를 추가하면 SELECT 에도 컬럼 추가 (없으면 생성자를 못 찾아 실행 시 오류)
- 객체(class)를 파라미터로 넘기면 getter 가 필요 (`ServerInfo` 처럼 `name()` 만 있는 클래스는 값을 풀어서 `@Param` 으로)
- 하나의 트랜잭션 안에서 같은 select 를 두 번 하면 1차 캐시 결과 (SESSION 범위). 다른 트랜잭션의 변경을 보려면 새 트랜잭션

## 테스트
- `mapper.MapperXmlTest` (DB 불필요): XML 파싱, 인터페이스 메서드 ↔ SQL id, 동적 SQL 결과(그리드 ORDER BY, 검색 조건, enum), LIKE 이스케이프
- 실제 실행·매핑: 실서버 curl + E2E (roadmap: Testcontainers)
