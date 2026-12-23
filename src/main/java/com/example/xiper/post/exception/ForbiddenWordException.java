package com.example.xiper.post.exception;

import com.example.xiper.common.exception.BusinessException;
import com.example.xiper.common.exception.ErrorCode;

public class ForbiddenWordException extends BusinessException {

    public ForbiddenWordException(String field, String word) {
        // 사용자 메시지: messages 의 error.POST_FORBIDDEN_WORD.word ('{0}' 은(는) …), 없으면 아래 한국어
        super(ErrorCode.POST_FORBIDDEN_WORD, "'" + word + "' 은(는) 게시글에 사용할 수 없는 단어입니다.",
                "금지어 '" + word + "' 포함 (field=" + field + ")", null,
                "error.POST_FORBIDDEN_WORD.word", new Object[]{word});
    }
}
