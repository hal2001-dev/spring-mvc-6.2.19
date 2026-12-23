package com.example.board.common.sql;

/**
 * INSERT 로 생성된 id 를 받는 그릇. 폼 객체에 id 필드를 만들지 않으려고 따로 넘긴다.
 *
 * <pre>{@code
 * <insert id="insertRow" useGeneratedKeys="true" keyProperty="key.id" keyColumn="id">
 * }</pre>
 * keyColumn 은 필수 — 빠지면 Oracle 드라이버가 id 대신 ROWID 를 돌려준다.
 */
public class GeneratedKey {

    private Long id;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
}
