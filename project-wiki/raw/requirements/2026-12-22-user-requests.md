# 사용자 요구 원문 (2026-12-22, 시간순)

1. "spring-mvc" → 빈 폴더 확인, 무엇을 할지 질문
2. "스프링 mvc 6.2.19 로 샘플 프로젝트를 생성 하고 싶어 / Jdk 는 17 / Db는 postgresql / 샘플은 게시판"
3. "Port는 상위의 ports.md 를 참조해" → API 대역 8007, PG 5439 배정, PORTS.md 등록
4. "배치를 실행시 시작시간 종료 시간 실행서버 성공여부 오류원인을 모니터링 할수 있는 배치 aspect 를 만들어줘"
5. "커스텀 exception을 만들고 오류시 사용자 메세지를 볼수 있게하고 해당오류를 출력 할수 있는 exception resolve 를 추가하고 오류메세지를 json, form 액션으로 출력 하게 해줘"
6. "사용자 접속시 접속시간 종료시간 서버ip 사용자ip 사용자 id 수행시간등을 모니터링 할수 있게 해줘"
7. "기본 Control Interceptoor 를 추가해서 로그인 되지 않은 사용자는 로그인 화면으로 보내게 해줘"
8. "그리고 기본 파일인 context.property를 사용 할거야" → `context.properties` 로 해석 (확인 필요 표시)
9. "기본 서블릿 Filter 가 필요 할까?" → 답변: 공통 Filter 클래스는 불필요, CSRF·보안 헤더 Filter 권장 (미구현, 사용자 결정 대기)
10. "기존에는 HTMLInput Filter 하고 Xss Filter가 있었는데" → 입력 escape 방식의 문제(이중 escape, JSON 미적용) 설명, 선택지 3개 제시 (결정 대기)
11. "json 일때도 문제가 없나?" → 실측: JSON 은 원문, 화면은 escape. nosniff 누락·프런트 innerHTML 주의 설명
12. "웹폼의 요소를 정형화 할수 있나 input이나 select checkbox 같은거" → 공통 폼 컴포넌트 + 공통코드 + 견본 화면 구현
13. "옆의 프로젝트를 확인 해서 해당 내용들 및 지금까지 작업한 내용들을 위키로 만들어줘 특히 컴포넌트의 사용법 같이 개발자가 참조 할수 있는 문서가 필요해" → 이 위키
14. "그리고 난 그리드가 필요해 정렬, 페이징이 가능 하고, 그리고 서버에서 그리드의 요소를 xml으로 만들어서 관리 하면 좋겠어 타이틀, 정렬가능, 출력 필드, 출력 변환 Class, 넓이, 수정 가능, 등을 관리 해서 서버에서 내려 주길 원해, 그리드 Library는 추천 해줘" → Tabulator 6.7.1 추천·적용, grids/*.xml
15. "그리드의 sort는 서버에서도 실행이 가능 하게 해줘" → sortMode="server"(기본)/"client"
16. "그리고 필요한 compnent 가 트리, 레이어 팝업, TOAST, MESSAGE, ajax loader, progress, 등이 필요 한데" → BoardUI (board-ui.js)

17. "응" (CSRF·보안 헤더·Jackson HTML-safe 적용, context.properties 유지 승인)
18. "다국어를 위해서 message 도 필요해"
19. "그리고 화면의 자바스크립트를 사용하기 위한  생성 정의  이벤트  액션 들을 하나의 스크립트 안에서 관리하고 싶은데"
20. "작업은 말고 일단 설명먼저" / "그리드 말고 다른게 있다면?" / "여러개가 있어도 되나?" / "컴포넌트 여러개 그리고 사용자 정의도" / "응 그래줘"
