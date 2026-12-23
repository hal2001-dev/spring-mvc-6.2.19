package com.example.xiper.common.sftp;

import com.example.xiper.common.exception.ExternalException;

/** SFTP 접속·전송 실패. */
public class SftpFailure extends ExternalException {

    private final boolean notFound;

    SftpFailure(boolean timeout, boolean notFound, String detail, Throwable cause) {
        super(timeout, detail, cause);
        this.notFound = notFound;
    }

    /** 원격 파일·폴더가 없음. */
    public boolean isNotFound() { return notFound; }
}
