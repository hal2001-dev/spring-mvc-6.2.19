package com.example.xiper.common.code;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * 공통코드 조회. 템플릿에서 {@code ${@codes.get('REGION')}} 으로 선택지를 가져온다.
 * 지금은 코드에 고정해 두었고, 실제로는 공통코드 테이블(그룹·코드·이름·정렬순서·사용여부)에서
 * 읽어 캐시하도록 바꾸면 된다 (화면 쪽은 그대로).
 */
@Component("codes")
public class CodeService {

    private final Map<String, List<CodeItem>> groups = new LinkedHashMap<>();
    /** 이름 다국어: messages 의 code.{그룹}.{값}. null 이면 아래 한국어 이름 그대로 (단위 테스트). */
    private final org.springframework.context.MessageSource messageSource;

    public CodeService() {
        this(null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public CodeService(org.springframework.context.MessageSource messageSource) {
        this.messageSource = messageSource;
        groups.put("REGION", List.of(
                new CodeItem("SEOUL", "서울"), new CodeItem("BUSAN", "부산"), new CodeItem("DAEGU", "대구"),
                new CodeItem("INCHEON", "인천"), new CodeItem("GWANGJU", "광주"), new CodeItem("ETC", "기타")));
        groups.put("GENDER", List.of(
                new CodeItem("M", "남성"), new CodeItem("F", "여성"), new CodeItem("N", "선택 안 함")));
        groups.put("INTEREST", List.of(
                new CodeItem("JAVA", "Java"), new CodeItem("SPRING", "Spring"), new CodeItem("DB", "데이터베이스"),
                new CodeItem("FRONT", "프런트엔드"), new CodeItem("INFRA", "인프라")));
    }

    /** 등록된 그룹 이름 (등록 순서). */
    public java.util.Set<String> groupNames() {
        return java.util.Collections.unmodifiableSet(groups.keySet());
    }

    /** 그룹의 선택지. 없는 그룹이면 오류 (오타를 바로 알 수 있게). */
    public List<CodeItem> get(String group) {
        List<CodeItem> items = raw(group);
        if (messageSource == null) {
            return items;
        }
        java.util.Locale locale = org.springframework.context.i18n.LocaleContextHolder.getLocale();
        return items.stream().map(item -> new CodeItem(item.value(), messageSource.getMessage(
                "code." + group + "." + item.value(), null, item.label(), locale))).toList();
    }

    /** 메시지 적용 전 원래 이름 (시스템 정보 화면에서 언어별 비교용). */
    public List<CodeItem> raw(String group) {
        List<CodeItem> items = groups.get(group);
        if (items == null) {
            throw new IllegalArgumentException("공통코드 그룹 없음: " + group);
        }
        return items;
    }

    public boolean contains(String group, String value) {
        return value != null && raw(group).stream().anyMatch(item -> item.value().equals(value));
    }

    /** 코드값 → 이름 (결과 화면 표시용). 없으면 코드값 그대로. */
    public String label(String group, String value) {
        return get(group).stream().filter(item -> item.value().equals(value))
                .map(CodeItem::label).findFirst().orElse(value);
    }
}
