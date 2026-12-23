# 예외 처리 (ErrorCode · BusinessException · GlobalExceptionResolver)

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [access-log.md](access-log.md), [login-interceptor.md](login-interceptor.md), [../api/endpoints.md](../api/endpoints.md), [../architecture/decisions.md](../architecture/decisions.md) ADR-006

## 요약
업무 오류는 **`ErrorCode` 에 정의하고 `BusinessException` 으로 던지기만** 한다. 사용자 메시지, 로그, HTTP 상태,
출력 형식(JSON 또는 오류 화면)은 `GlobalExceptionResolver` 가 한곳에서 처리한다.
같은 서비스를 화면 컨트롤러와 REST 컨트롤러가 같이 써도 각자 맞는 형식으로 응답된다.

## 빠른 시작

```java
// 1) ErrorCode 에 코드 추가 (상태 + 사용자 메시지)
MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "회원 정보를 찾을 수 없습니다."),

// 2) 서비스에서 던지기 — detail 은 로그·개발용 (사용자에게는 안 보임, 운영)
throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND, "member id=" + id + " 없음");

// 사용자 메시지를 상황에 맞게 바꿀 때 (3번째 인자가 detail)
throw new BusinessException(ErrorCode.POST_FORBIDDEN_WORD,
        "'" + word + "' 은(는) 사용할 수 없는 단어입니다.", "금지어 '" + word + "' (field=title)");

// 자주 쓰면 하위 클래스로 (PostNotFoundException 처럼)
public class MemberNotFoundException extends BusinessException {
    public MemberNotFoundException(long id) { super(ErrorCode.MEMBER_NOT_FOUND, "member id=" + id + " 없음"); }
}
```

컨트롤러에서는 **잡지 않는다**. try-catch 로 감싸 메시지를 만들지 말고 그대로 두면 리졸버가 처리한다.

## BusinessException 생성자

| 생성자 | 사용자 메시지 | detail |
|---|---|---|
| `(code)` | code 기본 메시지 | 없음 |
| `(code, detail)` | code 기본 메시지 | detail |
| `(code, userMessage, detail)` | userMessage | detail |
| `(code, userMessage, detail, cause)` | userMessage | detail + 원인 예외 |

getter: `getErrorCode()`, `getUserMessage()`, `getDetail()`. `getMessage()` 는 detail(없으면 사용자 메시지) — 배치 오류 원인에도 그대로 남는다.

## ErrorCode 목록

| 코드 | 상태 | 사용자 메시지 |
|---|---|---|
| `INVALID_INPUT` | 400 | 입력값을 확인해 주세요. (+ fieldErrors) |
| `BAD_REQUEST` | 400 | 요청 형식이 올바르지 않습니다. |
| `LOGIN_REQUIRED` | 401 | 로그인이 필요합니다. |
| `NOT_FOUND` | 404 | 요청하신 페이지를 찾을 수 없습니다. |
| `METHOD_NOT_ALLOWED` | 405 | 허용되지 않은 요청 방식입니다. |
| `UNSUPPORTED_MEDIA_TYPE` | 415 | 지원하지 않는 요청 형식입니다. |
| `INTERNAL_ERROR` | 500 | 일시적인 오류가 발생했습니다. 잠시 후 다시 시도해 주세요. |
| `POST_NOT_FOUND` | 404 | 요청하신 게시글을 찾을 수 없습니다. 삭제되었거나 주소가 잘못되었습니다. |
| `POST_FORBIDDEN_WORD` | 400 | 사용할 수 없는 단어가 포함되어 있습니다. |

## 출력 형식 결정 (`GlobalExceptionResolver.wantsJson`)
아래 중 하나면 **JSON**, 아니면 **오류 화면** (`templates/error/error.html`):
1. 핸들러가 `@ResponseBody` / `@RestController`
2. URL 이 `/api/` 로 시작
3. `X-Requested-With: XMLHttpRequest` (AJAX)
4. `Accept` 에 json 이 있고 text/html 은 없음

`ControlInterceptor` 도 같은 기준으로 401 JSON / 로그인 화면을 가른다.

### JSON
```json
{"status":400,"code":"INVALID_INPUT","message":"입력값을 확인해 주세요.","path":"/actions/post/api/posts",
 "traceId":"de99648e417f","timestamp":"2026-12-22T17:37:20+09:00","detail":"2개 필드 검증 실패",
 "fieldErrors":[{"field":"title","rejectedValue":"","message":"제목을 입력하세요."}]}
```
- 빈 값(detail 없음, fieldErrors 없음)은 키가 빠진다 (`@JsonInclude(NON_EMPTY)`).
- `timestamp` 는 ISO-8601 문자열 (ObjectMapper 설정과 무관하게 직렬화되도록).

### 오류 화면 (form 액션)
상태 코드, 사용자 메시지, fieldErrors 목록, 오류 코드, **추적 ID**("문의 시 알려 주세요"), 요청 경로, (개발 시) 상세.
GET 이 아니면 "입력 화면으로 돌아가기" 버튼 — `history.back()` 이라 브라우저가 입력값을 유지한다.
모델: `error`(ErrorResponse), `formSubmit`(boolean).

## 처리하는 예외

| 예외 | ErrorCode | detail 예 |
|---|---|---|
| `BusinessException` (하위 포함) | 예외의 코드 | 예외의 detail |
| `BindException`, `MethodArgumentNotValidException` (`@Valid`) | INVALID_INPUT | "N개 필드 검증 실패" + fieldErrors |
| `HandlerMethodValidationException` (파라미터 검증) | INVALID_INPUT | fieldErrors |
| `MethodArgumentTypeMismatchException` (`/actions/post/abc`) | BAD_REQUEST | "파라미터 'id' 값 'abc' 의 형식이…" |
| `MissingServletRequestParameterException` | BAD_REQUEST | 누락 파라미터 |
| `HttpMessageNotReadableException` (깨진 JSON) | BAD_REQUEST | 파싱 원인 |
| `HttpRequestMethodNotSupportedException` | METHOD_NOT_ALLOWED | + `Allow` 헤더 |
| `HttpMediaTypeNotSupportedException` | UNSUPPORTED_MEDIA_TYPE | |
| `NoHandlerFoundException`, `NoResourceFoundException` | NOT_FOUND | |
| 기타 Spring `ErrorResponse` | 상태 코드로 매핑 | |
| 그 외 모든 예외 | INTERNAL_ERROR | 예외 + 근본 원인 |

화면 form 의 검증 실패는 예외가 아니다 — 컨트롤러가 `BindingResult` 로 받아 같은 화면을 다시 그린다 ([form.md](form.md)).

## 로그
- 4xx: `WARN [traceId] GET /actions/post/9999 PostNotFoundException → 404 POST_NOT_FOUND | post id=9999 없음` (한 줄)
- 5xx: `ERROR` + 스택 트레이스
- 처리한 오류 코드는 접속 로그 `error_code` 에도 남는다 ([access-log.md](access-log.md)).

## 설정
`error.include-detail` (`context.properties`, 기본 true) — 응답에 `detail` 포함 여부. **운영에서는 false.**
detail 에는 사용자 입력값이 그대로 들어갈 수 있다 (예: 형식 오류 파라미터 값).

## 주의
- 컨트롤러 안의 `@ExceptionHandler` 가 있으면 그쪽이 먼저 처리한다 (리졸버는 `ExceptionHandlerExceptionResolver` 바로 다음).
  화면 전용 특수 처리가 아니면 만들지 않는다.
- 사용자 메시지에 내부 정보(id, SQL, 클래스명)를 넣지 않는다. 그런 것은 detail.
- 응답이 이미 커밋된 뒤(스트리밍 중) 오류는 덮어쓸 수 없다 — 로그만 남는다.

## 구현 위치 / 테스트
- `common/exception/{ErrorCode,BusinessException}.java`, `post/exception/{PostNotFoundException,ForbiddenWordException}.java`
- `common/error/{GlobalExceptionResolver,ErrorResponse}.java`, 등록: `WebConfig#extendHandlerExceptionResolvers`
- `templates/error/error.html`
- 테스트: `PostApiControllerTest`(JSON 7개), `PostControllerTest`(화면·Accept json), `PostServiceTest`(금지어)
