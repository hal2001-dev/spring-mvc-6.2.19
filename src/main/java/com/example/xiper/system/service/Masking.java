package com.example.xiper.system.service;

import java.util.regex.Pattern;

/**
 * 화면에 보여 주면 안 되는 값 가리기. "보여도 되는 것만 고른다" 가 원칙이고 이 클래스는 그 안에서의 2차 방어다.
 * <ul>
 *   <li>키 이름에 password·secret·token·credential·key 등이 있으면 값 전체를 가린다</li>
 *   <li>값 안의 URL 계정(user:pass@)·password= 파라미터는 그 부분만 가린다 (DB URL 에 섞여 들어오는 경우)</li>
 * </ul>
 */
public final class Masking {

    public static final String MASK = "******";

    private static final Pattern SENSITIVE_KEY = Pattern.compile(
            "(?i).*(password|passwd|pwd|secret|token|credential|private|api[-_.]?key|access[-_.]?key|secret[-_.]?key|\\.key$).*");
    private static final Pattern URL_USERINFO = Pattern.compile("(://[^/:@\\s]+):[^@/\\s]+@");
    private static final Pattern PASSWORD_PARAM = Pattern.compile("(?i)((?:password|pwd|passwd|secret|token)=)[^&;\\s]*");

    private Masking() {
    }

    public static boolean isSensitiveKey(String key) {
        return key != null && SENSITIVE_KEY.matcher(key).matches();
    }

    /** 키 기준으로 가린 값. 빈 값은 그대로 (설정 여부는 보이게). */
    public static String value(String key, String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        if (isSensitiveKey(key)) {
            return MASK;
        }
        return inline(value);
    }

    /** 값 안에 섞인 비밀번호만 가린다. */
    public static String inline(String value) {
        if (value == null) {
            return null;
        }
        String masked = URL_USERINFO.matcher(value).replaceAll("$1:" + MASK + "@");
        return PASSWORD_PARAM.matcher(masked).replaceAll("$1" + MASK);
    }
}
