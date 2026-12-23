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
