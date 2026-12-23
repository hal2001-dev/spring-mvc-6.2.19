# 그리드 (Tabulator + 서버 XML 정의)

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [ui.md](ui.md), [paging.md](paging.md), [exception.md](exception.md), [form.md](form.md), ADR-013

## 요약
컬럼(제목·필드·정렬 가능·**정렬 위치(서버/브라우저)**·출력 변환 Class·넓이·수정 가능 등)을 **서버의 `grids/{id}.xml`** 에서 관리하고,
화면은 `/actions/{서비스ID}/api/grids/{id}/meta` 로 받아서 그린다. **정렬·페이징은 서버에서** (ORDER BY + OFFSET/FETCH), 셀 수정은 PATCH.
새 그리드 = **XML 1개 + 데이터 제공자(GridDataProvider) 1개 + 화면 div 1개**. 컨트롤러·화면 JS 는 만들지 않는다.

라이브러리: **Tabulator 6.7.1** (MIT, 의존성 없음, `static/vendor/tabulator/6.7.1/` 에 포함 — CDN 불필요). 선정 이유는 아래 "라이브러리 비교".

## 구성

```
grids/posts.xml ──(기동 시 XSD 검증·로드)──▶ GridRegistry ──▶ GridService ──▶ GridApiController
                                                          │  정렬 화이트리스트         GET  /actions/{서비스ID}/api/grids/{id}/meta
                                                          │  출력 변환 Class 적용      GET  /actions/{서비스ID}/api/grids/{id}/data
                                                          ▼                            PATCH /actions/{서비스ID}/api/grids/{id}/rows/{key}
                                         GridDataProvider (빈, 예: postGridProvider)
화면: <div data-grid="posts"> + xiper-grid.js ──▶ Tabulator (remote 페이징·정렬, 더블클릭 수정)
```

| 파일 | 역할 |
|---|---|
| `src/main/resources/grids/grid.xsd` | XML 스키마 (속성 오타·잘못된 값 → 줄 번호와 함께 기동 실패, IDE 자동완성) |
| `src/main/resources/grids/*.xml` | 그리드 정의 |
| `common/grid/GridDefinitionLoader` | XML → 정의. XXE 차단, 스키마로 못 하는 규칙 검사 |
| `common/grid/GridRegistry` | 정의 보관, `grid.reload=true` 면 요청마다 다시 읽음 (개발용) |
| `common/grid/GridService` | meta / data / update. 정렬·수정 화이트리스트, 출력 변환 |
| `common/grid/GridDataProvider` | **개발자가 구현**: `fetch(GridQuery)`, `update(key, changes)` |
| `common/grid/GridFormatter` | **출력 변환 Class 인터페이스** |
| `common/grid/format/*` | 기본 출력 변환: `NumberFormatter`, `DateTimeFormatter`, `RelativeTimeFormatter`, `CodeLabelFormatter` |
| `common/grid/GridApiController` | 공통 API (그리드 수와 무관하게 하나) |
| `static/js/xiper-grid.js` | meta → Tabulator 설정 변환, 수정 저장, 오류 toast |

견본: `/actions/post-grid` (메뉴 "그리드").

## XML 정의 — 속성 전체

```xml
<grid xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="grid.xsd"
      id="posts" title="게시글" provider="postGridProvider" rowKey="id"
      pageSize="10" pageSizes="10,20,50" sortMode="server" defaultSort="id desc"
      formClass="com.example.xiper.post.domain.PostForm">

    <column field="id" title="번호" width="80" align="center" sortable="true" link="/actions/post/{id}"/>
    <column field="title" title="제목" minWidth="240" sortable="true" editable="true"/>
    <column field="viewCount" title="조회수" width="100" align="right" sortable="true"
            formatter="com.example.xiper.common.grid.format.NumberFormatter"/>
    <column field="createdAt" title="작성일" width="170" sortable="true"
            formatter="com.example.xiper.common.grid.format.DateTimeFormatter">
        <param name="pattern" value="yyyy-MM-dd HH:mm"/>
    </column>
</grid>
```

### `<grid>`
| 속성 | 필수 | 기본 | 설명 |
|---|---|---|---|
| `id` | ● | | URL 의 `{id}`. 소문자·숫자·하이픈 |
| `title` | ● | | |
| `service` | 필수 | 이 그리드를 쓰는 서비스 ID. API 는 `/actions/{service}/api/grids/{id}` 로만 열린다 ([service-url.md](service-url.md)) |
| `provider` | ● | | 데이터 제공자 **빈 이름**. 기동 시 존재·타입 확인 |
| `rowKey` | | `id` | 행 키 필드 (수정 API 의 `{key}`) |
| `pageSize` / `pageSizes` | | 10 / `10,20,50` | 서버는 `max(100, pageSizes 최댓값)` 초과 요청을 자른다 |
| `sortMode` | | `server` | **`server`**: 헤더 클릭 → `?sort=field,dir` → 서버 ORDER BY (전체 데이터 기준, 페이징과 일관). **`client`**: 받은 페이지 안에서만 브라우저 정렬, 서버는 항상 defaultSort |
| `defaultSort` | | (없으면 제공자가 정함) | `"필드 asc|desc"` 쉼표 구분. sortable 컬럼만 |
| `formClass` | | | 검증 어노테이션을 읽어 required·maxLength 자동 (폼 컴포넌트와 같은 규칙, [form.md](form.md)) |

### `<column>`
| 속성 | 기본 | 설명 |
|---|---|---|
| `field` ● | | 행 객체(record·getter·Map)의 필드 이름 |
| `title` ● | | 헤더 제목 |
| `width` / `minWidth` | | px |
| `align` | `left` | left / center / right |
| `visible` | true | false 면 숨김 (데이터는 내려감 — 민감 정보는 컬럼에 넣지 말 것) |
| `sortable` | false | 정렬 허용. **허용된 컬럼만 서버 ORDER BY 에 들어간다** |
| `sortColumn` | field 의 snake_case | 정렬할 DB 컬럼 (`createdAt` → `created_at`). `p.created_at` 처럼 별칭 가능. 화면에 안 내려감 |
| `editable` | false | 더블클릭 수정 |
| `editor` | `text` | text / textarea / number / select(`codeGroup` 필요) / checkbox / date |
| `required` / `maxLength` | formClass 에서 | 직접 지정하면 우선 |
| `codeGroup` | | 공통코드 그룹 → select 선택지, 표시는 코드 이름 |
| `formatter` | | **출력 변환 Class** FQCN (`GridFormatter` 구현). 화면에 안 내려감 |
| `<param name value>` | | formatter 에 넘길 값 |
| `link` | | 셀 링크 `"/actions/post/{id}"` — `{필드}` 는 URL 인코딩 치환. 사이트 내부 경로만 |

### 로더가 거부하는 정의 (기동 실패)
- 스키마 위반 (모르는 속성, `sortable="yes"`, `sortColumn="a; DROP …"`)
- field 중복, defaultSort 가 없거나 sortable 이 아닌 필드
- `editable` + `formatter` (변환된 값 "1,234" 를 편집·저장하면 데이터가 깨짐)
- `link` + `editable` (클릭·더블클릭 충돌), 외부 링크(`//`, `http:`)
- select 편집기에 codeGroup 없음, provider 빈 없음, formatter 클래스 없음/인터페이스 미구현, 공통코드 그룹 없음
- DOCTYPE·외부 엔티티 (XXE)

## 새 그리드 만들기 (예: 회원)

### 1. XML — `src/main/resources/grids/members.xml`
```xml
<grid xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="grid.xsd"
      id="members" title="회원" provider="memberGridProvider" defaultSort="name asc"
      formClass="com.example.xiper.member.domain.MemberForm">
    <column field="id" title="번호" width="80" align="center" sortable="true"/>
    <column field="name" title="이름" width="140" sortable="true" editable="true"/>
    <column field="region" title="지역" width="120" sortable="true" editable="true" editor="select" codeGroup="REGION"/>
    <column field="createdAt" title="가입일" width="130" sortable="true"
            formatter="com.example.xiper.common.grid.format.DateTimeFormatter">
        <param name="pattern" value="yyyy-MM-dd"/>
    </column>
</grid>
```

### 2. 데이터 제공자 — 정렬은 `query.sorts()` 를 Mapper 에 넘겨 ORDER BY 로
```java
@Component("memberGridProvider")
@Transactional(readOnly = true)
public class MemberGridProvider implements GridDataProvider {
    private final MemberMapper mapper;
    // 생성자

    @Override
    public PageResult<Member> fetch(GridQuery query) {
        long total = mapper.count(query.param("name"));
        List<Member> rows = mapper.findGridPage(query.param("name"), query.sorts(), query.offset(), query.size());
        return new PageResult<>(rows, query.page(), query.size(), total);
    }
```
```xml
<!-- MemberMapper.xml — s.column() 은 XML 에 선언된 컬럼만 (GridService 가 검사) → ${} 를 써도 안전.
     사용자가 보낸 문자열(s.field() 등)을 ${} 에 넣지 말 것 -->
<select id="findGridPage" resultType="Member">
    SELECT id, name, region, created_at FROM member
    <where><if test="name != null and name != ''">AND name = #{name}</if></where>
     ORDER BY
    <foreach collection="sorts" item="s" separator=", " close=", ">
        ${s.column()} <choose><when test="s.ascending()">ASC</when><otherwise>DESC</otherwise></choose>
    </foreach>
        id DESC                                          <!-- 같은 값 정렬 시 페이지 경계 고정 -->
     OFFSET #{offset} ROWS FETCH NEXT #{limit} ROWS ONLY
</select>
```
```java
    @Override
    @Transactional
    public Object update(String key, Map<String, Object> changes) {
        // changes 에는 XML 에서 editable="true" 인 필드만 들어온다.
        // 검증 실패: throw new GridValidationException(bindingResult) → 필드 오류 JSON
        // 업무 오류: throw new BusinessException(...)
        ...
        return 수정된_행;
    }
}
```
검색 조건은 화면 검색 폼의 입력값이 그대로 `query.param("name")` 으로 들어온다 (page·size·sort 제외).

### 3. 화면
```html
<form id="memberSearch" class="search"><input type="search" name="keyword"><button class="btn">검색</button></form>
<div id="memberGrid" class="xiper-grid" data-grid="members" data-search-form="memberSearch"></div>

<link rel="stylesheet" th:href="@{/vendor/tabulator/6.7.1/tabulator_simple.min.css}">
<script th:src="@{/vendor/tabulator/6.7.1/tabulator.min.js}"></script>
<script th:src="@{/js/xiper-grid.js}"></script>
<script>XiperGrid.create(document.getElementById('memberGrid'));</script>
```
`XiperGrid.create` 는 Tabulator 인스턴스를 Promise 로 돌려준다 → `.then(t => t.on('rowClick', …))` 로 추가 이벤트.

## 출력 변환 Class 만들기

```java
public class MaskFormatter implements GridFormatter {          // 예: 010-1234-5678 → 010-****-5678
    @Override
    public Object format(Object value, Object row, Map<String, String> params) {
        if (value == null) return null;
        String s = value.toString();
        return s.length() < 8 ? s : s.substring(0, 4) + "****" + s.substring(s.length() - 5);
    }
}
```
```xml
<column field="phone" title="연락처" formatter="com.example.xiper.common.grid.format.MaskFormatter"/>
```
- Spring 이 생성 (`createBean`) → 생성자로 빈 주입 가능 (`CodeLabelFormatter` 가 `CodeService` 를 받는 예)
- 클래스당 1개를 모든 요청이 공유 → **필드에 상태 저장 금지**, `DecimalFormat` 같은 비스레드안전 객체는 메서드 안에서 생성
- 반환값은 화면에서 **텍스트로** 출력된다 (HTML 을 돌려줘도 태그가 그대로 보임 — 의도된 동작)
- 변환은 **서버에서** → 마스킹한 원본은 브라우저로 가지 않는다 (화면 JS 포맷터와의 차이)

## API

| 요청 | 응답 |
|---|---|
| `GET /actions/post-grid/api/grids/posts/meta` | `{id, title, rowKey, pageSize, pageSizes, sortMode, defaultSort:[{field,dir}], columns:[{field,title,width,minWidth,align,visible,sortable,editable,editor,required,maxLength,options,link}]}` — `sortColumn`·`formatter` 는 안 내려감 |
| `GET /actions/post-grid/api/grids/posts/data?page=2&size=10&sort=author,desc&sort=id,asc&keyword=…` | `{data:[…], page, size, totalCount, totalPages, last_page, last_row}` (last_* 는 Tabulator 규약) |
| `PATCH /actions/post-grid/api/grids/posts/rows/23` `{"title":"새 제목"}` | 변환 적용된 수정 후 행 |

오류 (형식은 [exception.md](exception.md)):
| 경우 | 코드 |
|---|---|
| 없는 그리드 | 404 `GRID_NOT_FOUND` |
| sortable 아닌 필드·방향 오류·정렬 4개 이상 | 400 `GRID_INVALID_SORT` |
| editable 아닌 필드 수정 | 400 `GRID_FIELD_NOT_EDITABLE` |
| 검증 실패 | 400 `INVALID_INPUT` + fieldErrors |
| 업무 오류 (금지어 등) | 해당 ErrorCode |

> `sort=title,asc` 하나만 보낼 때 `@RequestParam List<String>` 은 쉼표로 쪼개 `["title","asc"]` 로 만든다 →
> 컨트롤러는 `MultiValueMap` 원본 값을 쓴다 (GridApiControllerTest).

## 화면 동작 (xiper-grid.js)
- 헤더 클릭 정렬, **Shift/Ctrl+클릭 다중 정렬** (서버에 sort 여러 개, 최대 3)
- 정렬·검색이 바뀌면 1페이지로
- 수정: **더블클릭** → Enter 저장 / Esc 취소. 클라이언트 검증(required·maxLength) → 서버 PATCH → 성공 toast, 실패 시 **원래 값 복원 + 오류 toast**
- 401 이면 로그인 화면으로 (돌아올 주소 포함)
- 셀 출력은 Tabulator 기본(plaintext, escape) / link 는 `textContent` 로 생성 → XSS 실측 안전

## 주의
1. **정렬 SQL 에 사용자 입력을 넣지 않는다.** `GridSort.column()`(XML 값)만 사용. `field()`·`query.params()` 는 바인딩 파라미터로만.
2. 정렬 컬럼에는 **인덱스**를 고려 (대량 테이블에서 `ORDER BY title` + OFFSET 은 느려짐). 수십만 건 이상이면 keyset 페이징 검토 (roadmap).
3. `visible="false"` 도 데이터는 내려간다. 보여 주면 안 되는 값은 XML 에 넣지 말 것.
4. `grid.reload=true` 는 개발용 (요청마다 XML 파싱). 운영은 false.
5. PATCH 는 `X-CSRF-TOKEN` 헤더를 자동으로 보낸다 ([security.md](security.md)). 화면 스크립트에서는 `data-component="grid"` 로 만들고 `rowClick @이름`·`saved @이름` 이벤트를 받는다 ([page-script.md](page-script.md)).

## 라이브러리 비교 (선정: Tabulator)

| | **Tabulator 6** | AG Grid Community | Toast UI Grid 4 | Grid.js |
|---|---|---|---|---|
| 라이선스 | MIT | MIT (고급 기능은 Enterprise 유료) | MIT | MIT |
| 의존성 | 없음 | 없음 | 없음 (tui 계열) | 없음 |
| 서버 페이징·정렬 | ● `paginationMode/sortMode: remote` | ● (서버 row model 은 Enterprise, 기본은 직접 구현) | ● dataSource | ● |
| 셀 편집·검증 | ● 내장 편집기·validator | ● | ● | ✕ |
| 다중 정렬·트리 데이터·컬럼 고정 | ● | ● (일부 Enterprise) | ● | 일부 |
| 크기 (min.js, 대략) | 455KB (실측) | 1MB 이상 | 수백 KB | 수십 KB |
| 유지보수 | 활발 (6.7.1, 2026-10 npm 확인) | 매우 활발 | 최근 릴리스 뜸함 (도입 전 확인) | 보통 |
| 한국어 문서 | 없음 (영문 충실) | 없음 | **있음** | 없음 |

- **Tabulator**: 무료 범위에서 서버 페이징·정렬·편집·검증·다중 정렬이 모두 되고 설정이 JSON 객체라 **서버 XML → JSON 메타 → 설정 변환**이 단순하다.
- AG Grid: 기능 최강이지만 대용량 서버 모델·엑셀 내보내기 등은 Enterprise. 대규모 사내 시스템이면 재검토.
- Toast UI Grid: 국내 사례·한국어 문서 장점, 다만 최근 릴리스가 뜸함.
- Grid.js: 가볍지만 편집 기능이 없어 요구(수정 가능)에 맞지 않음.

## 출처
- 코드: `common/grid/*`, `common/grid/GridApiController`, `post/service/PostGridProvider`, `post/mapper/PostMapper#findGridPage` + `mapper/PostMapper.xml`, `static/js/xiper-grid.js`
- 테스트: `GridDefinitionLoaderTest` 7, `GridServiceTest` 8, `GridApiControllerTest` 2, `FormattersTest` 2, 브라우저 E2E `e2e/ui-e2e.mjs`
- Tabulator: https://tabulator.info/docs/6.7 (remote pagination·sorting, editing)
