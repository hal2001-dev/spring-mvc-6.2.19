package com.example.xiper.post.domain;

import java.time.LocalDateTime;

/** post 테이블 한 행. 컬럼명(snake_case)은 MyBatis 가 생성자 인자 이름(camelCase)에 자동 매핑한다 (RootConfig). */
public record Post(
        Long id,
        String title,
        String content,
        String author,
        int viewCount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
