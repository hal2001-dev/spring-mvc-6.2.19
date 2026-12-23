package com.example.xiper.common.file;

import java.util.List;

/** 화면에 내려 주는 첨부 목록 (표시 순서대로)과 업로드 제한. 제한은 화면의 사전 안내용이고 서버가 다시 검사한다. */
public record AttachmentList(List<Item> files, int maxCount, long maxSize, List<String> extensions) {

    public record Item(long id, String fileName, long fileSize) {
    }
}
