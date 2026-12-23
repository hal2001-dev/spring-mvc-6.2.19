-- Oracle 12c 계정 만들기 (앱이 실행하지 않는다. DBA 가 PDB 에 접속해 한 번 실행)
--   sqlplus system@//호스트:1521/PDB서비스명 @create-user.sql
-- 12c 는 CDB 루트가 아니라 PDB 에 만들어야 한다 (루트에서는 ORA-65096).
-- 테이블스페이스(USERS)는 환경에 맞게 바꾼다.
CREATE USER board IDENTIFIED BY "&board_password"
    DEFAULT TABLESPACE users
    QUOTA UNLIMITED ON users;

-- IDENTITY 컬럼은 내부에서 시퀀스를 만들므로 CREATE SEQUENCE 도 필요하다
GRANT CREATE SESSION, CREATE TABLE, CREATE SEQUENCE TO board;
