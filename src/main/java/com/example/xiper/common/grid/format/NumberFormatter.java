package com.example.xiper.common.grid.format;

import com.example.xiper.common.grid.GridFormatter;
import java.text.DecimalFormat;
import java.util.Map;

/**
 * 숫자 → 천 단위 구분. param: pattern (기본 "#,##0"), suffix (예: "회").
 */
public class NumberFormatter implements GridFormatter {

    @Override
    public Object format(Object value, Object row, Map<String, String> params) {
        if (!(value instanceof Number number)) {
            return value;
        }
        // DecimalFormat 은 스레드 안전하지 않으므로 호출마다 만든다.
        String text = new DecimalFormat(params.getOrDefault("pattern", "#,##0")).format(number);
        return text + params.getOrDefault("suffix", "");
    }
}
