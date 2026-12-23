package com.example.xiper.common.ftp;

import com.example.xiper.common.exception.ExternalException;

/** FTP·FTPS 접속·전송 실패. */
public class FtpFailure extends ExternalException {

    private final boolean notFound;

    FtpFailure(boolean timeout, boolean notFound, String detail, Throwable cause) {
        super(timeout, detail, cause);
        this.notFound = notFound;
    }

    /** 원격 파일·폴더가 없음. */
    public boolean isNotFound() { return notFound; }
}
