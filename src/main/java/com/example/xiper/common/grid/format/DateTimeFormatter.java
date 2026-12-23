package com.example.xiper.common.grid.format;

import com.example.xiper.common.grid.GridFormatter;
import java.time.temporal.TemporalAccessor;
import java.util.Map;

/**
 * 날짜·시간 → 문자열. param: pattern (기본 "yyyy-MM-dd HH:mm").
 */
public class DateTimeFormatter implements GridFormatter {

    @Override
    public Object format(Object value, Object row, Map<String, String> params) {
        if (!(value instanceof TemporalAccessor temporal)) {
            return value;
        }
        String pattern = params.getOrDefault("pattern", "yyyy-MM-dd HH:mm");
        return java.time.format.DateTimeFormatter.ofPattern(pattern).format(temporal);
    }
}
