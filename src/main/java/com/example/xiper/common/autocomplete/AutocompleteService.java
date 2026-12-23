package com.example.xiper.common.autocomplete;

import com.example.xiper.common.exception.BusinessException;
import com.example.xiper.common.exception.ErrorCode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;

/** 검색 대상({@link AutocompleteSource})을 찾아 권한·항목·건수를 확인하고 검색한다. */
@Service
public class AutocompleteService {

    static final int MAX_LIMIT = 50;
    private static final int MAX_KEYWORD = 100;

    public record Column(String field, String label) {
    }

    /** @param more 보여 준 것 말고도 더 있음 */
    public record Result(List<Column> columns, List<AutocompleteItem> items, boolean more) {
    }

    private final Map<String, AutocompleteSource> sources = new LinkedHashMap<>();
    private final MessageSource messages;

    public AutocompleteService(List<AutocompleteSource> sources, MessageSource messages) {
        this.messages = messages;
        for (AutocompleteSource source : sources) {
            if (!source.id().matches("[a-z][a-z0-9-]*")) {
                throw new IllegalStateException("자동완성 id 형식 오류 (소문자로 시작, 소문자·숫자·하이픈): " + source.id());
            }
            if (this.sources.put(source.id(), source) != null) {
                throw new IllegalStateException("자동완성 id 중복: " + source.id());
            }
        }
    }

    /** @param fields 보일 항목과 순서. 비어 있으면 전부 */
    public Result search(String serviceId, String userId, String sourceId, String keyword, List<String> fields, int limit) {
        AutocompleteSource source = sources.get(sourceId);
        if (source == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "자동완성 대상 없음: " + sourceId);
        }
        if (!source.allows(serviceId, userId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED, "자동완성 " + sourceId + " 권한 없음: " + serviceId + ", " + userId);
        }
        List<String> shown = fields.isEmpty() ? source.fields() : fields;
        if (!source.fields().containsAll(shown)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "자동완성 " + sourceId + " 에 없는 항목: " + shown + " (가능: " + source.fields() + ")");
        }
        List<Column> columns = shown.stream().map(f -> new Column(f, label(sourceId, f))).toList();
        String q = keyword == null ? "" : keyword.trim();
        if (q.isEmpty() || q.length() > MAX_KEYWORD) {
            return new Result(columns, List.of(), false);
        }
        int size = Math.max(1, Math.min(limit, MAX_LIMIT));
        List<AutocompleteItem> found = source.search(q, size + 1);      // 하나 더 읽어 "더 있음" 을 안다
        List<AutocompleteItem> items = new ArrayList<>();
        for (AutocompleteItem item : found.subList(0, Math.min(size, found.size()))) {
            AutocompleteItem picked = AutocompleteItem.of(item.value(), item.text());
            shown.forEach(f -> picked.with(f, item.fields().get(f)));
            items.add(picked);
        }
        return new Result(columns, items, found.size() > size);
    }

    private String label(String sourceId, String field) {
        return messages.getMessage("autocomplete." + sourceId + "." + field, null, field, LocaleContextHolder.getLocale());
    }
}
