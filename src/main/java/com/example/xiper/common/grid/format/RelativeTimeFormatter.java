package com.example.xiper.common.grid.format;

import com.example.xiper.common.grid.GridFormatter;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 시각 → "방금 전 / N분 전 / N시간 전 / N일 전", 30일 이상은 yyyy-MM-dd.
 */
public class RelativeTimeFormatter implements GridFormatter {

    private final Clock clock;
    /** 문구 다국어 (format.relative.*). null 이면 한국어. */
    private final org.springframework.context.MessageSource messageSource;

    @org.springframework.beans.factory.annotation.Autowired
    public RelativeTimeFormatter(org.springframework.context.MessageSource messageSource) {
        this(Clock.systemDefaultZone(), messageSource);
    }

    RelativeTimeFormatter(Clock clock) {
        this(clock, null);
    }

    RelativeTimeFormatter(Clock clock, org.springframework.context.MessageSource messageSource) {
        this.clock = clock;
        this.messageSource = messageSource;
    }

    private String text(String key, String korean, long n) {
        String fallback = korean.replace("{0}", String.valueOf(n));
        return messageSource == null ? fallback : messageSource.getMessage(key, new Object[]{n}, fallback,
                org.springframework.context.i18n.LocaleContextHolder.getLocale());
    }

    @Override
    public Object format(Object value, Object row, Map<String, String> params) {
        if (!(value instanceof LocalDateTime time)) {
            return value;
        }
        Duration ago = Duration.between(time, LocalDateTime.now(clock));
        if (ago.isNegative() || ago.toMinutes() < 1) {
            return text("format.relative.now", "방금 전", 0);
        }
        if (ago.toHours() < 1) {
            return text("format.relative.minutes", "{0}분 전", ago.toMinutes());
        }
        if (ago.toDays() < 1) {
            return text("format.relative.hours", "{0}시간 전", ago.toHours());
        }
        if (ago.toDays() < 30) {
            return text("format.relative.days", "{0}일 전", ago.toDays());
        }
        return time.toLocalDate().toString();
    }
}
