package com.example.xiper.common.i18n;

import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

/**
 * 다국어 메시지 조회 도우미. 현재 요청의 언어(LocaleContextHolder — LocaleResolver 가 정함)로 찾는다.
 * <pre>
 * Java:      messages.get("post.created")            messages.get("login.welcome", userId)
 * 템플릿:    #{post.created}                         #{login.welcome(${userId})}
 * JS:        XiperUI.t('js.saved')                   (head 에서 js.* 키만 내려줌 — {@link #js()})
 * </pre>
 */
@Component("i18n")
public class Messages {

    private static final String BASENAME = "messages";
    private static final String JS_PREFIX = "js.";

    private final MessageSource messageSource;
    private final Map<Locale, Map<String, String>> jsCache = new ConcurrentHashMap<>();

    public Messages(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    public String get(String key, Object... args) {
        return messageSource.getMessage(key, args, key, LocaleContextHolder.getLocale());
    }

    /** 키가 없으면 defaultMessage (한국어 기본값을 코드에 둔 곳 — ErrorCode·CodeService 등). */
    public String getOrDefault(String key, String defaultMessage, Object... args) {
        return messageSource.getMessage(key, args, defaultMessage, LocaleContextHolder.getLocale());
    }

    /**
     * 화면 JS 용 문구 (js.* 키만). 브라우저로 내려가므로 js. 로 시작하는 키만 노출한다.
     * 키 목록은 기본 파일(messages.properties) 기준, 값은 현재 언어.
     */
    public Map<String, String> js() {
        Locale locale = LocaleContextHolder.getLocale();
        return jsCache.computeIfAbsent(locale, l -> {
            ResourceBundle base = ResourceBundle.getBundle(BASENAME, Locale.ROOT,
                    ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES));
            Map<String, String> map = new TreeMap<>();
            for (String key : base.keySet()) {
                if (key.startsWith(JS_PREFIX)) {
                    map.put(key, messageSource.getMessage(key, null, key, l));
                }
            }
            return Map.copyOf(map);
        });
    }
}
