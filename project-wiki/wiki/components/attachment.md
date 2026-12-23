# 첨부 파일 (목록 · 업로드 · 순서 변경 · 삭제 · 다운로드)

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [page-script.md](page-script.md), [service-url.md](service-url.md), [security.md](security.md), [../data/schema.md](../data/schema.md), ADR-024

## 요약
순번 · 파일명(확장자 아이콘, 누르면 다운로드) · 사이즈 표. 수정 화면에서는 파일 추가 · 순서 변경(▲▼ 또는 끌어 놓기) · 개별 삭제까지 한다.
업무는 **컨트롤러를 만들지 않고** `AttachmentOwner` 구현 하나와 템플릿 한 줄만 추가한다. 예: 게시글 상세(조회만)·수정 화면.

## 빠른 시작
1. 업무의 `service` 패키지에 구현 추가 (예: `PostAttachmentOwner`)
```java
@Component
public class OrderAttachmentOwner implements AttachmentOwner {
    public String serviceId() { return "order"; }            // 화면의 서비스 ID
    public boolean allows(long orderId, String userId, Action action) {   // READ, ADD, REORDER, DELETE
        Order order = orderService.get(orderId);             // 없으면 예외 (404)
        return action == Action.READ || order.isEditableBy(userId);      // 주문 화면과 같은 규칙
    }
}
```
2. 템플릿 (`<form>` 밖에)
```html
<div th:replace="~{fragments/attachment :: box(refId=${order.id}, readonly=false)}"></div>
```
3. 대상을 지우는 service 메서드에서 `attachments.deleteAll("order", id)` (같은 트랜잭션)

다른 정의 안에 직접 둘 때: `<div data-component="attachment" data-name="files" data-ref-id="23">` + `components/attachment.js`.
이벤트 `change(파일 목록)`, 기능 `files()`, `reload()`.

## 권한
- 공통 코드는 권한을 모른다. 요청마다 `allows(대상, 로그인 사용자, 동작)` 을 묻고 `false` 면 403 `ACCESS_DENIED`.
- 권한 없음은 예외가 아니라 **`false`**. 예외는 대상이 없을 때만 — 목록을 줄 때 버튼 표시용으로도 부른다.
- 목록 응답의 `actions` 에 있는 동작의 버튼만 보인다. `readonly=true` 화면은 허용돼도 조회만.
- 화면에서 서비스를 지정하지 않는다. 지금 화면 주소의 서비스 ID 를 쓴다.
- 배치·다른 service 에서 `AttachmentService.delete(…, userId)` 를 부르면 같은 확인을 거친다. 사용자가 없으면 `null` 이 넘어간다. `deleteAll` 은 확인하지 않으므로 부르는 쪽이 먼저 확인한다.

**다른 화면에서 같은 파일을 다룰 때** (예: 관리자 화면 `post-admin` 이 게시글 파일을): 구현을 하나 더 만들고 `storeId()` 로 소속을 알려 준다. 화면이 소속을 보내지 않으므로 사용자가 바꿀 수 없다.
```java
public String serviceId() { return "post-admin"; }   // 접근하는 화면
public String storeId()   { return "post"; }         // 파일의 소속 (기본값은 serviceId)
public boolean allows(long refId, String userId, Action action) { return adminAccess.isAdmin(userId); }
```

## API
| 메서드 | URL (`/actions/{서비스ID}/api/files/{refId}` 뒤) | 설명 |
|---|---|---|
| GET | | `{files:[{id,fileName,fileSize}], maxCount, maxSize, extensions, actions}` |
| POST | | multipart, 이름 `file`, 한 번에 하나 |
| PUT | `/order` | `{"ids":[3,1,2]}` 새 순서 전체 |
| GET | `/{id}` | 다운로드 |
| DELETE | `/{id}` | 삭제 |

POST·PUT·DELETE 는 바뀐 뒤의 목록을 돌려준다.

## 동작 규칙
- 변경은 **바로 저장**된다 (화면의 저장 버튼과 무관). 새 글은 번호가 없으므로 등록한 뒤 수정 화면에서 첨부한다.
- 본문은 디스크 `{file.upload-dir}/yyyy/MM/{UUID}`, 원래 이름·크기·순서는 `attachment` 테이블.
- 업로드가 롤백되면 저장한 파일을 지우고, 삭제는 **커밋된 뒤에만** 디스크에서 지운다.
- 순서 변경은 지금 목록 전체와 id 가 같아야 한다. 그사이 바뀌었으면 409 `FILE_LIST_CHANGED` + 화면이 목록을 다시 읽는다.
- 제한(개수·크기·확장자)은 화면이 먼저 안내하고 서버가 다시 검사한다. 설정: [../config/files.md](../config/files.md).

| 코드 | 상태 | 경우 |
|---|---|---|
| `FILE_NOT_FOUND` | 404 | 없음, 다른 대상의 파일, 디스크에 없음 |
| `FILE_EMPTY` · `FILE_TOO_MANY` · `FILE_TYPE_NOT_ALLOWED` | 400 | 빈 파일 · 개수 초과 · 확장자 |
| `FILE_TOO_LARGE` | 413 | 설정 크기 또는 요청 한도 50MB 초과 |
| `ACCESS_DENIED` | 403 | `allows` 가 `false` |
| `FILE_LIST_CHANGED` | 409 | 순서 변경 중 목록이 바뀜 |

## 보안
- 저장 이름은 서버가 만든 UUID (확장자 없음). 원래 이름은 경로·제어 문자를 떼고 DB 에만 둔다.
- 다운로드는 항상 `Content-Disposition: attachment` + `application/octet-stream` — 올린 HTML 이 우리 주소에서 실행되지 않게.
- 파일은 id 만으로 찾지 않고 소속(`storeId`)·대상까지 맞아야 한다. `AttachmentOwner` 가 없는 서비스 주소는 404.
- 업로드 본문은 로그인·CSRF 헤더 검사 뒤에 해석한다. 필터·인터셉터에서 `getParameter` 를 부르면 이 순서가 깨진다 (`WebAppInitializer`, `SupportedLocaleChangeInterceptor` 참고).

## 주의
- **확장자만 검사한다.** 파일 내용 확인과 백신 검사는 없다.
- 상대 경로 `data/files` 는 서버를 실행한 위치 기준. 운영은 절대 경로로, 서버가 여러 대면 공유 저장소로. 백업은 DB 와 함께.
- 데모의 `PostAttachmentOwner` 는 글이 있는지만 본다 — 글 수정과 마찬가지로 로그인한 누구나 바꿀 수 있다.
- 같은 대상에 동시에 올리면 개수 제한을 조금 넘거나 순서 값이 같을 수 있다 (같으면 id 순).

## 확장
- 아이콘: `attachment.js` 의 `KINDS`(확장자 → 종류) + `xiper-ui.css` 의 `.attachment-icon[data-kind=…]`. 목록에 없는 확장자는 회색.
- 저장소 교체(S3 등): `FileStorage`.

## 구현 위치 · 테스트
`common/file/*`, `mapper/AttachmentMapper.xml`, `static/js/components/attachment.js`, `templates/fragments/attachment.html`, `post/service/PostAttachmentOwner`
`AttachmentServiceTest` 8, `AttachmentApiControllerTest` 1, `PostServiceTest`, 브라우저 E2E "첨부" 6항목
