# Roadmap

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [features/requirements.md](features/requirements.md), [issues/resolved/ISSUE-006.md](issues/resolved/ISSUE-006.md)

## 결정 대기 (사용자)
| 항목 | 제안 | 관련 |
|---|---|---|
| (없음) | | |

## 다음 후보
| 우선 | 항목 | 이유 |
|---|---|---|
| 높음 | Oracle 12c 실서버 검증 | 소스와 단위 테스트까지만 됨 (FR-23) |
| 높음 | Mapper SQL 통합 테스트 (Testcontainers) | XML 구조는 MapperXmlTest, 실제 실행·결과 매핑은 지금 실서버로만 확인 |
| 높음 | 실제 인증 (Spring Security 또는 사용자 테이블) + 역할 | 데모 로그인은 아무 ID 나 통과 → 시스템 정보(admin.user-ids)도 이름만으로 통과 |
| 중간 | 게시글에 등록 사용자 ID 저장 → 작성자만 글·첨부 수정·삭제 | 작성자가 직접 입력한 이름이라 권한 판단에 쓸 수 없음 ([attachment](components/attachment.md)) |
| 중간 | 첨부 파일 내용 확인·백신 검사 | 지금은 확장자만 검사 |
| 중간 | 공통코드 DB 테이블 + 캐시 | 지금은 코드에 고정 |
| 중간 | 그리드: 엑셀/CSV 내보내기, 컬럼 숨김 사용자 설정 저장, 헤더 필터 | 사내 목록 화면 공통 요구 |
| 중간 | 그리드 keyset 페이징 옵션 | OFFSET 은 대용량에서 느림 |
| 중간 | 다중 서버: 진행률 저장소(DB/Redis), 배치 중복 실행 방지(ShedLock) | 지금은 단일 서버 전제 |
| 낮음 | 페이지 번호 공통 조각 (`fragments/paging`) | 목록 템플릿마다 복사 중 |
| 중간 | 관리자·견본 화면 문구 다국어 키 전환 (배치·접속 모니터링, 폼·UI 견본) | 지금 한국어 고정 ([i18n](components/i18n.md#범위-2026-12-22)) |
| 중간 | XiperPage 단위 테스트 (jsdom 등) | 지금은 브라우저 E2E 로만 검증 |
| 낮음 | 운영 HTTPS: 세션 쿠키 Secure + HSTS | [security](components/security.md#운영-체크) |
| 낮음 | E2E 를 `mvn verify` 에 연결 | 지금은 수동 |
| 낮음 | Flyway 마이그레이션 | schema.sql IF NOT EXISTS 방식 한계 |
