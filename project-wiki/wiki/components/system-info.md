# 시스템 정보 화면 (/actions/system-info)

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [config-encryption.md](config-encryption.md), [i18n.md](i18n.md), [mybatis.md](mybatis.md), [security.md](security.md), ADR-019

## 요약
관리자가 **서버 환경 · 설정(context.properties) · 메시지 · 공통코드 · 그리드 정의 · SQL 목록**을 한 화면에서 조회한다 (읽기 전용).
보안 원칙: **보여 줄 항목만 고른다(허용 목록)** + 민감한 값은 가린다 + 관리자만 + 운영에서 끌 수 있다.

## 사용
- 메뉴 "시스템 정보" (관리자에게만 보임) 또는 `/actions/system-info`, 탭은 주소 `#config` `#messages` … 로 바로 열림
- 탭 키보드: ← →. 각 표 위 검색칸, "파일 값이 아닌 것만", "번역 누락만"

| 탭 | 내용 |
|---|---|
| 서버 환경 | 서버 이름·IP·PID, 서블릿 컨테이너, 시작 시각·가동 시간, 시간대·Locale·문자셋 / Java·JVM·OS·CPU·힙·스레드·GC / DB 상태(응답 ms)·제품·드라이버·URL·계정, 커넥션 풀(사용 중/대기/전체/연결 대기) / 라이브러리 버전 |
| 설정 | context.properties 의 **키만**: 실제 적용 값, 출처(context.properties · 시스템 속성 · 환경 변수), 덮어쓴 경우 파일 값, 파일 주석(설명), 암호화 여부 |
| 메시지 | messages.properties(ko) · messages_en.properties 키별 비교, **번역 누락 표시** |
| 공통코드 | 그룹·값·한국어·영어 이름 |
| 서비스 | 서비스 ID·이름(`service.{ID}`)·주소·컨트롤러, 공통 주소, 현재 권한 구현 클래스 |
| 그리드 · SQL | grids/*.xml 정의 요약, MyBatis 에 등록된 SQL(Mapper.메서드·종류·XML 파일) — SQL 본문은 보이지 않음 |

## 접근 제어
| 설정 | 동작 |
|---|---|
| `sysinfo.enabled=false` | `/actions/system-info/**` 전체 404 (화면이 없는 것처럼) |
| `admin.user-ids=admin,ops` | 이 ID 만. 그 외 로그인 사용자 → 403 `ACCESS_DENIED`, 메뉴 안 보임 |
| 미로그인 | 로그인 화면 (`ControlInterceptor`) |
`AdminInterceptor` (`/actions/system-info/**`, `/api/admin/**`) → `AdminAccess` 빈. 실제 역할 테이블이 생기면 `AdminAccess#isAdmin` 만 바꾼다.
> ⚠ 데모 로그인은 비밀번호가 없어 누구나 `admin` 으로 로그인할 수 있다. **실제 인증 전에는 운영에서 `sysinfo.enabled=false`.**

## 보여 주지 않는 것 (의도)
| 항목 | 이유 |
|---|---|
| 환경 변수 전체, 시스템 속성 전체 | 클라우드·CI 토큰, 다른 앱 비밀번호가 섞여 있다 |
| JVM 실행 인자 | `-Ddb.password=…` 처럼 비밀번호를 넘기는 경우 |
| 홈·클래스패스·설치 경로 | 서버 구조 노출 (파일은 이름만) |
| 암호화된 설정의 평문 | 복호화 자체를 하지 않는다 ([config-encryption.md](config-encryption.md)) |
| 세션·쿠키·CSRF 토큰 | |
| DB 연결 오류 메시지 | 접속 정보가 섞일 수 있어 예외 종류만 |

### 값 가리기 (`system/service/Masking`)
- 키 이름에 `password` `passwd` `pwd` `secret` `token` `credential` `private` `api-key` `access-key` `.key` → `******` (비어 있으면 "(비어 있음)" — 설정 여부는 보이게)
- 값 안의 `user:비밀번호@` (URL 계정), `password=…` 파라미터 → 그 부분만 `******`
- 새 비밀 설정은 **키 이름에 위 단어를 넣는다** (예: `mail.smtp.password`, `api.partner.secret`)

## 확장
- 서버 항목 추가: `SystemInfoService#server()` 에 `new Item(이름, 값)` — 값이 비밀이 될 수 있는지 먼저 확인
- 탭 추가: 서비스 메서드 → 컨트롤러 model → `admin/system.html` 탭·패널 (`data-tab`/`data-panel`, 표는 `data-table` + 검색칸 `data-filter`) — 화면 스크립트 `pages/admin-system.js` 는 그대로 동작

## 구현 위치 / 테스트
- `system/service/{AdminAccess,Masking,SystemInfoService}`, `system/controller/{AdminInterceptor,SystemInfoController,SystemWebConfigurer}`, `templates/admin/system.html`, `static/js/pages/admin-system.js`
- `system.service.SystemInfoTest` 4 (가리기, 접근 규칙, 설정 = 파일 키만·실제 값·출처·주석, 메시지 누락), `ConfigCryptoTest` (암호화 값 미복호화), E2E 3 (403·메뉴, 탭·가림·검색, 메시지 누락 0·키보드·DB·SQL)
