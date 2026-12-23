# 페이징 (PageResult)

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [README.md](README.md), [../api/endpoints.md](../api/endpoints.md)

## 요약
목록 조회 결과와 페이지 계산(전체 페이지, 페이지 번호 블록 10개, 이전/다음, 글 번호)을 담는 record.
게시판·배치 이력·접속 이력이 모두 이것을 쓴다. JSON API 에서는 `content, page, size, totalCount` 로 직렬화된다.

## 빠른 시작

```java
// 서비스: page 는 1부터
public PageResult<Member> getPage(int page, String keyword) {
    int current = Math.max(page, 1);
    long total = repository.count(keyword);
    List<Member> rows = repository.findPage(keyword, (current - 1) * PAGE_SIZE, PAGE_SIZE);
    return new PageResult<>(rows, current, PAGE_SIZE, total);
}
```
```sql
-- 저장소: OFFSET/FETCH (PostgreSQL·Oracle 12c 공용)
SELECT ... FROM member ORDER BY id DESC OFFSET #{offset} ROWS FETCH NEXT #{limit} ROWS ONLY
```
```html
<!-- 템플릿: 검색 조건을 링크에 유지 -->
<tr th:each="m, stat : ${result.content}">
    <td th:text="${result.rowNumber(stat.index)}">1</td> ...
</tr>
<nav class="pagination">
    <a th:if="${result.hasPrevious()}" th:href="@{/members(page=${result.page - 1}, keyword=${keyword})}">&laquo; 이전</a>
    <th:block th:each="p : ${#numbers.sequence(result.startPage(), result.endPage())}">
        <strong th:if="${p == result.page}" th:text="${p}">1</strong>
        <a th:unless="${p == result.page}" th:href="@{/members(page=${p}, keyword=${keyword})}" th:text="${p}">2</a>
    </th:block>
    <a th:if="${result.hasNext()}" th:href="@{/members(page=${result.page + 1}, keyword=${keyword})}">다음 &raquo;</a>
</nav>
```

## API

| 메서드 | 설명 |
|---|---|
| `content()`, `page()`, `size()`, `totalCount()` | record 컴포넌트 |
| `totalPages()` | 최소 1 (0건이어도 1페이지 — `#numbers.sequence(1, 0)` 역순 방지) |
| `startPage()`, `endPage()` | 페이지 번호 블록 (10개 단위) |
| `hasPrevious()`, `hasNext()` | 이전/다음 링크 표시 여부 |
| `rowNumber(index)` | 최신 글이 큰 번호인 글 번호 |

## 주의
- 검색어 LIKE 는 `%`·`_` 를 이스케이프한다 (`SqlLike.contains` 를 Mapper XML `<bind>` 로) — [mybatis.md](mybatis.md).
- PostgreSQL 에서 `#{kw} IS NULL OR ...` 처럼 null 파라미터를 SQL 로 비교하면 타입 추론 오류가 난다 → `<where><if>` 로 조건 자체를 빼기 (`PostMapper.xml`, `AccessLogMapper.xml`).
- 페이지 마크업은 아직 조각이 아니다 (3곳 복사). 조각화는 roadmap.

## 구현 위치
- `common/paging/PageResult.java`, 사용: `PostService`, `BatchMonitorService`, `AccessMonitorService`
