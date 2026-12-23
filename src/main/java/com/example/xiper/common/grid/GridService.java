package com.example.xiper.common.grid;

import com.example.xiper.common.code.CodeItem;
import com.example.xiper.common.code.CodeService;
import com.example.xiper.common.exception.BusinessException;
import com.example.xiper.common.exception.ErrorCode;
import com.example.xiper.common.form.FormMetadata;
import com.example.xiper.common.paging.PageResult;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Service;
import org.springframework.util.ClassUtils;

/**
 * 그리드 정의(XML)와 데이터 제공자를 연결한다.
 * <ul>
 *   <li>meta: 화면용 컬럼 정보 (sortColumn·formatter 같은 서버 내부 정보는 빼고)</li>
 *   <li>data: 정렬 화이트리스트 검사 → 제공자 조회 → 출력 변환 Class 적용</li>
 *   <li>update: editable 컬럼만 허용 → 제공자 수정</li>
 * </ul>
 */
@Service
public class GridService implements SmartInitializingSingleton {

    /** 정렬 조건 최대 개수 (ORDER BY 남용 방지). */
    static final int MAX_SORTS = 3;

    private final GridRegistry registry;
    private final ApplicationContext context;
    private final FormMetadata formMeta;
    private final CodeService codes;
    private final Map<String, GridFormatter> formatters = new ConcurrentHashMap<>();
    private final org.springframework.context.MessageSource messageSource;

    public GridService(GridRegistry registry, ApplicationContext context, FormMetadata formMeta, CodeService codes,
                       org.springframework.context.MessageSource messageSource) {
        this.registry = registry;
        this.context = context;
        this.formMeta = formMeta;
        this.codes = codes;
        this.messageSource = messageSource;
    }

    /** titleKey 가 있으면 요청 언어 문구, 없거나 키가 없으면 title. */
    private String text(String key, String fallback) {
        return key == null ? fallback : messageSource.getMessage(key, null, fallback,
                org.springframework.context.i18n.LocaleContextHolder.getLocale());
    }

    /** 기동 시 모든 정의의 provider 빈·formatter 클래스·codeGroup·formClass 를 확인 (오타는 기동 실패). */
    @Override
    public void afterSingletonsInstantiated() {
        for (GridDefinition grid : registry.all()) {
            provider(grid);
            formClass(grid);
            for (GridColumn column : grid.columns()) {
                if (column.formatter() != null) {
                    formatter(column.formatter());
                }
                if (column.codeGroup() != null) {
                    codes.get(column.codeGroup());
                }
            }
        }
    }

    public GridMeta meta(String gridId) {
        GridDefinition grid = registry.get(gridId);
        Class<?> formClass = formClass(grid);
        List<GridMeta.Column> columns = grid.columns().stream().map(c -> new GridMeta.Column(
                c.field(), text(c.titleKey(), c.title()), c.width(), c.minWidth(), c.align(), c.visible(), c.sortable(),
                c.editable(), c.editable() ? c.editor() : null,
                c.required() != null ? c.required() : formClass != null && formMeta.required(formClass, c.field()),
                c.maxLength() != null ? c.maxLength() : formClass == null ? null : formMeta.maxLength(formClass, c.field()),
                c.codeGroup() == null ? null : codes.get(c.codeGroup()),
                c.link())).toList();
        List<GridMeta.Sort> sorts = grid.defaultSort().stream()
                .map(s -> new GridMeta.Sort(s.field(), s.direction())).toList();
        return new GridMeta(grid.id(), text(grid.titleKey(), grid.title()), grid.rowKey(), grid.pageSize(), grid.pageSizes(),
                grid.sortMode().name().toLowerCase(), sorts, columns);
    }

    /**
     * @param sortSpecs "field,asc" 형식 (여러 개 가능). 비면 XML defaultSort.
     */
    public GridPage data(String gridId, int page, int size, List<String> sortSpecs, Map<String, String> params) {
        GridDefinition grid = registry.get(gridId);
        int safeSize = Math.min(Math.max(size <= 0 ? grid.pageSize() : size, 1), grid.maxPageSize());
        int safePage = Math.max(page, 1);
        List<GridSort> sorts = parseSorts(grid, sortSpecs);

        PageResult<?> result = provider(grid).fetch(new GridQuery(safePage, safeSize, sorts, params));
        List<Map<String, Object>> rows = new ArrayList<>(result.content().size());
        for (Object row : result.content()) {
            rows.add(toRow(grid, row));
        }
        return new GridPage(rows, result.page(), result.size(), result.totalCount(), result.totalPages());
    }

    public Map<String, Object> update(String gridId, String key, Map<String, Object> changes) {
        GridDefinition grid = registry.get(gridId);
        if (changes == null || changes.isEmpty()) {
            throw BusinessException.withMessage(ErrorCode.INVALID_INPUT, "error.EMPTY_CHANGE", "빈 변경");
        }
        for (String field : changes.keySet()) {
            boolean editable = grid.column(field).map(GridColumn::editable).orElse(false);
            if (!editable) {
                // 화면을 조작해 조회수·작성일 같은 컬럼을 보내도 서버가 거부한다.
                throw new BusinessException(ErrorCode.GRID_FIELD_NOT_EDITABLE, "grid=" + gridId + " field=" + field);
            }
        }
        Object updated = provider(grid).update(key, changes);
        return toRow(grid, updated);
    }

    private List<GridSort> parseSorts(GridDefinition grid, List<String> specs) {
        if (specs == null || specs.isEmpty() || grid.sortMode() == GridDefinition.SortMode.CLIENT) {
            // client 모드는 서버 정렬 요청을 무시하고 항상 defaultSort (페이지 경계가 흔들리지 않게)
            return grid.defaultSort();
        }
        if (specs.size() > MAX_SORTS) {
            throw BusinessException.withMessage(ErrorCode.GRID_INVALID_SORT, "error.GRID_INVALID_SORT.max",
                    "sort 개수=" + specs.size(), MAX_SORTS);
        }
        List<GridSort> sorts = new ArrayList<>();
        for (String spec : specs) {
            String[] parts = spec.split(",", 2);
            String field = parts[0].trim();
            String dir = parts.length > 1 ? parts[1].trim().toLowerCase() : "asc";
            GridColumn column = grid.column(field)
                    .filter(GridColumn::sortable)
                    .orElseThrow(() -> new BusinessException(ErrorCode.GRID_INVALID_SORT, "sort field=" + field));
            if (!dir.equals("asc") && !dir.equals("desc")) {
                throw new BusinessException(ErrorCode.GRID_INVALID_SORT, "sort dir=" + dir);
            }
            // SQL 에는 사용자가 보낸 문자열이 아니라 XML 에 적힌 컬럼명이 들어간다.
            sorts.add(new GridSort(field, column.sortColumn(), dir.equals("asc")));
        }
        return List.copyOf(sorts);
    }

    private Map<String, Object> toRow(GridDefinition grid, Object row) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put(grid.rowKey(), RowReader.read(row, grid.rowKey()));
        for (GridColumn column : grid.columns()) {
            Object value = RowReader.read(row, column.field());
            if (column.formatter() != null) {
                value = formatter(column.formatter()).format(value, row, column.params());
            }
            out.put(column.field(), value);
        }
        if (grid.columns().stream().anyMatch(c -> c.link() != null)) {
            // link 의 {필드} 가 행에 없으면 화면에서 링크를 만들 수 없으므로 원본 값을 함께 둔다 (덮어쓰지 않음).
            for (GridColumn column : grid.columns()) {
                if (column.link() != null) {
                    for (String ref : linkFields(column.link())) {
                        out.putIfAbsent(ref, RowReader.read(row, ref));
                    }
                }
            }
        }
        return out;
    }

    private static List<String> linkFields(String link) {
        List<String> fields = new ArrayList<>();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\{([a-zA-Z0-9]+)}").matcher(link);
        while (m.find()) {
            fields.add(m.group(1));
        }
        return fields;
    }

    private GridDataProvider provider(GridDefinition grid) {
        if (!context.containsBean(grid.provider())) {
            throw new IllegalStateException("그리드 " + grid.id() + ": provider 빈 없음 '" + grid.provider() + "'");
        }
        Object bean = context.getBean(grid.provider());
        if (!(bean instanceof GridDataProvider provider)) {
            throw new IllegalStateException("그리드 " + grid.id() + ": '" + grid.provider()
                    + "' 은 GridDataProvider 가 아님 (" + bean.getClass().getName() + ")");
        }
        return provider;
    }

    private Class<?> formClass(GridDefinition grid) {
        if (grid.formClass() == null) {
            return null;
        }
        try {
            return ClassUtils.forName(grid.formClass(), getClass().getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("그리드 " + grid.id() + ": formClass 없음 " + grid.formClass(), e);
        }
    }

    /** 출력 변환 Class 는 클래스당 하나만 만들어 재사용 (Spring 이 생성 → 생성자 주입 가능). */
    private GridFormatter formatter(String className) {
        return formatters.computeIfAbsent(className, name -> {
            Class<?> type;
            try {
                type = ClassUtils.forName(name, getClass().getClassLoader());
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException("출력 변환 Class 없음: " + name, e);
            }
            if (!GridFormatter.class.isAssignableFrom(type)) {
                throw new IllegalStateException("출력 변환 Class 는 GridFormatter 구현이어야 함: " + name);
            }
            AutowireCapableBeanFactory factory = context.getAutowireCapableBeanFactory();
            return (GridFormatter) factory.createBean(type);
        });
    }

    /** 화면용 그리드 정보. */
    public record GridMeta(String id, String title, String rowKey, int pageSize, List<Integer> pageSizes,
                           String sortMode, List<Sort> defaultSort, List<Column> columns) {

        public record Sort(String field, String dir) {
        }

        public record Column(String field, String title, Integer width, Integer minWidth, String align,
                             boolean visible, boolean sortable, boolean editable, String editor,
                             boolean required, Integer maxLength, List<CodeItem> options, String link) {
        }
    }

    /**
     * 데이터 응답. Tabulator 원격 페이징 규약에 맞춰 last_page·last_row·data 를 쓴다.
     */
    public record GridPage(List<Map<String, Object>> data, int page, int size, long totalCount, int totalPages) {

        @com.fasterxml.jackson.annotation.JsonProperty("last_page")
        public int lastPage() {
            return totalPages;
        }

        @com.fasterxml.jackson.annotation.JsonProperty("last_row")
        public long lastRow() {
            return totalCount;
        }
    }
}
