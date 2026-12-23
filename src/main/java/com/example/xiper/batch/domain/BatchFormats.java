package com.example.xiper.batch.domain;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/** 오류 원인·소요 시간 문자열 변환. */
public final class BatchFormats {

    static final int MAX_ERROR_MESSAGE = 1000;
    static final int MAX_STACK = 8000;
    static final int MAX_RESULT = 500;

    private BatchFormats() {
    }

    /**
     * 예외와 그 원인(cause) 체인을 한 줄로 만든다.
     * 예) "IllegalStateException: 외부 연동 실패 ← ConnectException: Connection refused"
     * 맨 끝이 근본 원인(root cause)이다.
     */
    public static String errorMessage(Throwable e) {
        List<String> parts = new ArrayList<>();
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Throwable t = e; t != null && seen.add(t); t = t.getCause()) {
            String msg = t.getMessage();
            parts.add(t.getClass().getSimpleName() + (msg == null ? "" : ": " + msg));
        }
        return truncate(String.join(" ← ", parts), MAX_ERROR_MESSAGE);
    }

    public static String stackTrace(Throwable e) {
        StringWriter writer = new StringWriter();
        e.printStackTrace(new PrintWriter(writer));
        return truncate(writer.toString(), MAX_STACK);
    }

    public static String result(Object value) {
        return value == null ? null : truncate(String.valueOf(value), MAX_RESULT);
    }

    public static String duration(Long ms) {
        if (ms == null) {
            return "-";
        }
        if (ms < 1000) {
            return ms + "ms";
        }
        if (ms < 60_000) {
            return String.format("%.1f초", ms / 1000.0);
        }
        return (ms / 60_000) + "분 " + (ms % 60_000) / 1000 + "초";
    }

    static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }
}
