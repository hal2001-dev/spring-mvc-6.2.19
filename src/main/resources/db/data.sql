-- 테이블이 비어 있을 때만 페이징 확인용 샘플 글 23건 입력
INSERT INTO post (title, content, author, view_count, created_at, updated_at)
SELECT '샘플 게시글 ' || n,
       '샘플 게시글 ' || n || '번의 내용입니다.' || chr(10) || '여러 줄 내용도 그대로 표시됩니다.',
       CASE WHEN n % 3 = 0 THEN '관리자' WHEN n % 3 = 1 THEN '홍길동' ELSE '김철수' END,
       n * 3,
       now() - ((23 - n) || ' hours')::interval,
       now() - ((23 - n) || ' hours')::interval
FROM generate_series(1, 23) AS n
WHERE NOT EXISTS (SELECT 1 FROM post);

-- 테이블이 비어 있을 때만 샘플 사용자 (자동완성 확인용. 김퇴사는 use_yn = 'N' 이라 검색되지 않는다)
INSERT INTO app_user (user_id, user_name, dept_name, position_name, email, use_yn)
SELECT * FROM (VALUES
    ('admin', '관리자', '정보시스템팀', '팀장', 'admin@example.com', 'Y'),
    ('hong', '홍길동', '정보시스템팀', '과장', 'hong@example.com', 'Y'),
    ('hong2', '홍길동', '영업1팀', '대리', 'hong2@example.com', 'Y'),
    ('kimcs', '김철수', '영업1팀', '차장', 'kimcs@example.com', 'Y'),
    ('kimyh', '김영희', '인사팀', '대리', 'kimyh@example.com', 'Y'),
    ('kimms', '김민수', '재무팀', '사원', 'kimms@example.com', 'Y'),
    ('leeys', '이영수', '영업2팀', '부장', 'leeys@example.com', 'Y'),
    ('leejh', '이지훈', '정보시스템팀', '사원', 'leejh@example.com', 'Y'),
    ('parkjs', '박지성', '영업2팀', '과장', 'parkjs@example.com', 'Y'),
    ('parksy', '박서연', '인사팀', '팀장', 'parksy@example.com', 'Y'),
    ('choimj', '최민정', '재무팀', '차장', 'choimj@example.com', 'Y'),
    ('jungwh', '정우혁', '감사팀', '과장', 'jungwh@example.com', 'Y'),
    ('oldkim', '김퇴사', '영업1팀', '대리', 'oldkim@example.com', 'N')
) AS sample
WHERE NOT EXISTS (SELECT 1 FROM app_user);
