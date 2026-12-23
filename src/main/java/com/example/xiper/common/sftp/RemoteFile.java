package com.example.xiper.common.sftp;

import java.time.Instant;

/** 원격 폴더 목록의 한 항목. path 는 다른 메서드에 그대로 넘길 수 있다. */
public record RemoteFile(String name, String path, long size, Instant modifiedAt, boolean directory) {
}
