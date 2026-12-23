package com.example.xiper.common.paging;

import java.util.List;

/**
 * 페이지 조회 결과. page 는 1부터 시작한다.
 * 화면 하단 페이지 번호는 BLOCK_SIZE 개씩 묶어서 보여준다.
 */
public record PageResult<T>(List<T> content, int page, int size, long totalCount) {

    private static final int BLOCK_SIZE = 10;

    public int totalPages() {
        return Math.max(1, (int) Math.ceil((double) totalCount / size));
    }

    public int startPage() {
        return ((page - 1) / BLOCK_SIZE) * BLOCK_SIZE + 1;
    }

    public int endPage() {
        return Math.min(startPage() + BLOCK_SIZE - 1, totalPages());
    }

    public boolean hasPrevious() {
        return page > 1;
    }

    public boolean hasNext() {
        return page < totalPages();
    }

    /** 목록의 글 번호(최신 글이 가장 큰 번호). */
    public long rowNumber(int index) {
        return totalCount - (long) (page - 1) * size - index;
    }
}
