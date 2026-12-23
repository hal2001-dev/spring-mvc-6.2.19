package com.example.xiper.common.exception;

/** 외부 시스템(HTTP·SFTP·FTP) 연동 실패. 잡지 않으면 502/504 로 응답된다. */
public class ExternalException extends BusinessException {

    public ExternalException(boolean timeout, String detail, Throwable cause) {
        super(timeout ? ErrorCode.EXTERNAL_TIMEOUT : ErrorCode.EXTERNAL_ERROR, null, detail, cause);
    }

    public boolean isTimeout() {
        return getErrorCode() == ErrorCode.EXTERNAL_TIMEOUT;
    }
}
