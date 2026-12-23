-- 테이블이 비어 있을 때만 페이징 확인용 샘플 글 23건 입력 (db/data.sql 의 Oracle 판)
INSERT INTO post (title, content, author, view_count, created_at, updated_at)
SELECT '샘플 게시글 ' || n,
       '샘플 게시글 ' || n || '번의 내용입니다.' || CHR(10) || '여러 줄 내용도 그대로 표시됩니다.',
       CASE WHEN MOD(n, 3) = 0 THEN '관리자' WHEN MOD(n, 3) = 1 THEN '홍길동' ELSE '김철수' END,
       n * 3,
       CURRENT_TIMESTAMP - NUMTODSINTERVAL(23 - n, 'HOUR'),
       CURRENT_TIMESTAMP - NUMTODSINTERVAL(23 - n, 'HOUR')
  FROM (SELECT LEVEL AS n FROM dual CONNECT BY LEVEL <= 23)
 WHERE NOT EXISTS (SELECT 1 FROM post)
/
-- 테이블이 비어 있을 때만 샘플 사용자
INSERT INTO app_user (user_id, user_name, dept_name, position_name, email, use_yn)
SELECT * FROM (
    SELECT 'admin' AS user_id, '관리자' AS user_name, '정보시스템팀' AS dept_name, '팀장' AS position_name, 'admin@example.com' AS email, 'Y' AS use_yn FROM dual UNION ALL
    SELECT 'hong', '홍길동', '정보시스템팀', '과장', 'hong@example.com', 'Y' FROM dual UNION ALL
    SELECT 'hong2', '홍길동', '영업1팀', '대리', 'hong2@example.com', 'Y' FROM dual UNION ALL
    SELECT 'kimcs', '김철수', '영업1팀', '차장', 'kimcs@example.com', 'Y' FROM dual UNION ALL
    SELECT 'kimyh', '김영희', '인사팀', '대리', 'kimyh@example.com', 'Y' FROM dual UNION ALL
    SELECT 'kimms', '김민수', '재무팀', '사원', 'kimms@example.com', 'Y' FROM dual UNION ALL
    SELECT 'leeys', '이영수', '영업2팀', '부장', 'leeys@example.com', 'Y' FROM dual UNION ALL
    SELECT 'leejh', '이지훈', '정보시스템팀', '사원', 'leejh@example.com', 'Y' FROM dual UNION ALL
    SELECT 'parkjs', '박지성', '영업2팀', '과장', 'parkjs@example.com', 'Y' FROM dual UNION ALL
    SELECT 'parksy', '박서연', '인사팀', '팀장', 'parksy@example.com', 'Y' FROM dual UNION ALL
    SELECT 'choimj', '최민정', '재무팀', '차장', 'choimj@example.com', 'Y' FROM dual UNION ALL
    SELECT 'jungwh', '정우혁', '감사팀', '과장', 'jungwh@example.com', 'Y' FROM dual UNION ALL
    SELECT 'oldkim', '김퇴사', '영업1팀', '대리', 'oldkim@example.com', 'N' FROM dual
) WHERE NOT EXISTS (SELECT 1 FROM app_user)
/
