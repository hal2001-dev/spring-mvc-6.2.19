package com.example.xiper.common.file;

import java.util.List;
import java.util.Set;

/**
 * 화면에 내려 주는 첨부 목록 (표시 순서대로), 업로드 제한, 지금 사용자가 할 수 있는 동작.
 * 제한과 동작은 화면 표시용이고 서버가 요청마다 다시 검사한다.
 */
public record AttachmentList(List<Item> files, int maxCount, long maxSize, List<String> extensions,
                             Set<AttachmentOwner.Action> actions) {

    public record Item(long id, String fileName, long fileSize) {
    }
}
