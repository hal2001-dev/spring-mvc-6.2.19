package com.example.xiper.common.grid.format;

import com.example.xiper.common.code.CodeService;
import com.example.xiper.common.grid.GridFormatter;
import java.util.Map;

/**
 * 코드값 → 이름 (SEOUL → 서울). param: group (공통코드 그룹, 필수).
 * Spring 이 생성하므로 빈을 생성자로 받을 수 있다는 예시이기도 하다.
 */
public class CodeLabelFormatter implements GridFormatter {

    private final CodeService codes;

    public CodeLabelFormatter(CodeService codes) {
        this.codes = codes;
    }

    @Override
    public Object format(Object value, Object row, Map<String, String> params) {
        String group = params.get("group");
        if (value == null || group == null) {
            return value;
        }
        return codes.label(group, value.toString());
    }
}
