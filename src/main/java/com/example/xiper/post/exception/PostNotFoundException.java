package com.example.xiper.post.exception;

import com.example.xiper.common.exception.BusinessException;
import com.example.xiper.common.exception.ErrorCode;

public class PostNotFoundException extends BusinessException {

    public PostNotFoundException(long id) {
        super(ErrorCode.POST_NOT_FOUND, "post id=" + id + " 없음");
    }
}
