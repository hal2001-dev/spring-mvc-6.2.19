package com.example.xiper.common.web;

import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 리다이렉트 후 한 번 보여 줄 메시지 (fragments/common :: flash).
 * 문장이 아니라 **메시지 키**를 넘긴다 → 화면이 그릴 때 사용자의 언어로 바뀐다.
 * <pre>Flash.message(redirect, "post.created");
 * Flash.message(redirect, "login.welcome", userId);</pre>
 */
public final class Flash {

    public static final String KEY = "messageKey";
    public static final String ARGS = "messageArgs";

    private Flash() {
    }

    public static void message(RedirectAttributes redirect, String messageKey, Object... args) {
        redirect.addFlashAttribute(KEY, messageKey);
        redirect.addFlashAttribute(ARGS, args);
    }
}
