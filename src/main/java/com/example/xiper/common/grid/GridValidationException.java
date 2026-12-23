package com.example.xiper.common.grid;

import org.springframework.validation.BindException;
import org.springframework.validation.BindingResult;

/**
 * 그리드 셀 수정 검증 실패. GlobalExceptionResolver 가 BindException 과 똑같이 fieldErrors 로 응답한다.
 * (BindException 은 checked 라 GridDataProvider#update 시그니처를 바꾸지 않으려고 unchecked 로 감쌌다.)
 */
public class GridValidationException extends RuntimeException {

    private final transient BindingResult bindingResult;

    public GridValidationException(BindingResult bindingResult) {
        super(bindingResult.getErrorCount() + "개 필드 검증 실패");
        this.bindingResult = bindingResult;
    }

    public BindException toBindException() {
        return new BindException(bindingResult);
    }
}
