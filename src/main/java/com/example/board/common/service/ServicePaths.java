package com.example.board.common.service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** URL 규칙 한곳: {contextRoot}/actions/{서비스ID}/... , JSON 은 /actions/{서비스ID}/api/... */
public final class ServicePaths {

    public static final String PREFIX = "/actions/";
    public static final Pattern ID = Pattern.compile("[a-z][a-z0-9-]{0,49}");
    private static final Pattern PATH = Pattern.compile("^/actions/([^/]+)(/.*)?$");

    private ServicePaths() {
    }

    /** contextRoot 를 뺀 경로에서 서비스 ID. 규칙에 맞지 않으면 null. */
    public static String serviceId(String path) {
        Matcher m = PATH.matcher(path);
        return m.matches() ? m.group(1) : null;
    }

    /** /actions/{서비스ID}/api/… (그리고 공통 /api/…) */
    public static boolean isApi(String path) {
        Matcher m = PATH.matcher(path);
        if (m.matches()) {
            String rest = m.group(2);
            return rest != null && (rest.equals("/api") || rest.startsWith("/api/"));
        }
        return path.startsWith("/api/");
    }

    /** 서비스 주소 만들기: url("post", "/23/edit") → /actions/post/23/edit */
    public static String url(String serviceId, String rest) {
        return PREFIX + serviceId + (rest == null ? "" : rest);
    }
}
