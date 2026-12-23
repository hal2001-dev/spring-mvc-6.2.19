# Related Projects — 다른 프로젝트 참조

**상태**: active
**마지막 업데이트**: 2026-12-22
**관련 페이지**: [deployment/ports.md](deployment/ports.md), [references.md](references.md), [architecture/decisions.md](architecture/decisions.md)

## 요약
`~/workspace/projects/personal/` 아래 형제 프로젝트 중 이 프로젝트가 **형식을 따르거나 비교 대상으로 삼는** 것.
다른 프로젝트 링크는 이 페이지에서만 관리한다.

> 링크 규칙: wiki-viewer 는 프로젝트 밖 상대경로를 깨진 링크로 처리하므로,
> **뷰어 딥링크**(wiki-viewer 실행 중일 때 클릭) + **파일 경로**(백틱)를 함께 적는다.

## 공용 문서·인프라
| 대상 | 경로 / 포트 | 관계 |
|---|---|---|
| 포트 레지스트리 | `~/workspace/projects/personal/PORTS.md` | **단일 진실 공급원.** API 8007 / PG 5439 등록 (2026-12-22) |

## 형제 프로젝트
| 프로젝트 | 포트 | 관계 | 링크 |
|---|---|---|---|
| **wiki-viewer** | 3003 | 이 위키를 읽는 뷰어 (`project-wiki/` 자동 발견) | [이 위키 열기](http://localhost:3003/?project=spring-mvc.6.2.19&path=wiki/index.md) · `wiki-viewer/` |
| **apt-map** | 3007 / 8006 / 5438 | 위키 형식의 직접 원형 (CLAUDE.md 스키마·raw/wiki 3-layer·구현 기록 루틴·ISSUE/ADR 형식) | [apt-map CLAUDE.md](http://localhost:3003/?project=apt-map&path=CLAUDE.md) · `apt-map/project-wiki/CLAUDE.md` |
| cains-note | 3006 / 5437 | apt-map 위키의 원형, lint 바인딩 점검 | `cains-note/project-wiki/CLAUDE.md` |
| **eGovFrame3.8.1** | 8080 (로컬 샘플) | 비교 대상: 같은 "게시판 + REST" 를 eGovFrame 3.8 / Spring 4.3 / MyBatis / JSP / web.xml 로 구현. 이 프로젝트의 컨텍스트 분리(ADR-005)·필터 분리 개념의 출발점 | `eGovFrame3.8.1/wiki-page.html` (단일 HTML 위키), `eGovFrame3.8.1/export/egovframe-sample/` |
| springboot-4.1.1 | 3004 / 8004·8005 | 같은 Spring 계열의 Boot 4 버전. 코딩 규칙(한글 주석, "왜"를 쓴다)·127.0.0.1 바인딩 정책 참고 | `springboot-4.1.1/docs/09-coding-convention.md`, `springboot-4.1.1/docs/13-network.md` |
| monitoring | 8003 | API 대역 포트를 화면 겸용으로 쓰는 선례 (ADR-004) | `monitoring/project-wiki/CLAUDE.md` |

## eGovFrame3.8.1 과의 대응
| 주제 | eGovFrame3.8.1 | 이 프로젝트 |
|---|---|---|
| 기반 | eGovFrame RTE 3.8 / Spring 4.3.16 / JDK 1.8 | Spring 6.2.19 / JDK 17 / Jakarta EE 10 |
| 설정 | web.xml + context-*.xml + dispatcher-servlet.xml | `WebAppInitializer` + `RootConfig`/`BatchConfig`/`WebConfig` (Java Config) |
| 화면 | JSP + JSTL | Thymeleaf 3.1 (+ 공통 폼 조각) |
| DB 접근 | MyBatis 3.4 매퍼 XML | MyBatis 3.5.19 Mapper XML (ADR-018) |
| 화면/REST 필터 분리 | `WebCommonFilter` 를 `/action/*` 에만 매핑 (XSS 치환은 TODO) | 경로 분리 대신 `wantsJson` 판별 + Interceptor; 입력 XSS Filter 없음 (ADR-010) |
| REST 인증 | HMAC 서버-투-서버 Filter, IP 화이트리스트 | 세션 로그인 + 401 JSON (서버 간 인증은 없음) |
| 컨텍스트 계층 | Root(context-*) / Servlet(dispatcher) | 같음 (ADR-005) |

## 출처
- `~/workspace/projects/personal/PORTS.md`, 각 프로젝트 `project-wiki/CLAUDE.md`, `eGovFrame3.8.1/wiki-page.html`
