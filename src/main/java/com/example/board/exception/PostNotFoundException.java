package com.example.board.exception;

public class PostNotFoundException extends BusinessException {

    public PostNotFoundException(long id) {
        super(ErrorCode.POST_NOT_FOUND, "post id=" + id + " 없음");
    }
}
