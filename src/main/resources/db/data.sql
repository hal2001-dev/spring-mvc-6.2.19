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
