package com.example.xiper.common.grid;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.util.StringUtils;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

/**
 * grids/*.xml → {@link GridDefinition}.
 * <ul>
 *   <li>grids/grid.xsd 로 검증 (속성 오타·잘못된 값은 줄 번호와 함께 실패)</li>
 *   <li>XXE 방지: DOCTYPE·외부 엔티티·외부 스키마 접근 금지</li>
 *   <li>스키마로 못 하는 규칙 검사: 필드 중복, 기본 정렬 대상, link 형식, editable+formatter 금지</li>
 * </ul>
 */
public class GridDefinitionLoader {

    private static final String SCHEMA = "grids/grid.xsd";

    private final Schema schema;

    public GridDefinitionLoader() {
        try (InputStream xsd = new ClassPathResource(SCHEMA).getInputStream()) {
            SchemaFactory factory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
            factory.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            this.schema = factory.newSchema(new StreamSource(xsd));
        } catch (IOException | SAXException e) {
            throw new IllegalStateException("그리드 스키마를 읽을 수 없음: " + SCHEMA, e);
        }
    }

    public GridDefinition load(Resource resource) {
        String source = resource.getDescription();
        try (InputStream in = resource.getInputStream()) {
            Element root = parse(in, source).getDocumentElement();
            return toDefinition(root, source);
        } catch (IOException e) {
            throw new IllegalStateException("그리드 정의를 읽을 수 없음: " + source, e);
        }
    }

    private Document parse(InputStream in, String source) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setNamespaceAware(true);
            factory.setSchema(schema);
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new FailFast(source));
            return builder.parse(in);
        } catch (ParserConfigurationException | SAXException | IOException e) {
            throw new IllegalStateException("그리드 정의 오류: " + e.getMessage(), e);
        }
    }

    private GridDefinition toDefinition(Element grid, String source) {
        List<GridColumn> columns = new ArrayList<>();
        Set<String> fields = new HashSet<>();
        NodeList nodes = grid.getElementsByTagName("column");
        for (int i = 0; i < nodes.getLength(); i++) {
            Element c = (Element) nodes.item(i);
            GridColumn column = toColumn(c);
            if (!fields.add(column.field())) {
                throw invalid(source, "컬럼 field 중복: " + column.field());
            }
            if (column.editable() && column.formatter() != null) {
                // 편집기는 원본 값을 다뤄야 한다. 변환된 값("1,234", "3분 전")을 편집·저장하면 데이터가 깨진다.
                throw invalid(source, "editable 컬럼에는 formatter 를 쓸 수 없음: " + column.field());
            }
            if (column.link() != null && (!column.link().startsWith("/") || column.link().startsWith("//"))) {
                throw invalid(source, "link 는 사이트 내부 경로(/로 시작)만 가능: " + column.field());
            }
            if (column.link() != null && column.editable()) {
                throw invalid(source, "link 와 editable 을 같이 쓸 수 없음 (클릭이 겹침): " + column.field());
            }
            if ("select".equals(column.editor()) && column.editable() && column.codeGroup() == null) {
                throw invalid(source, "select 편집기는 codeGroup 필요: " + column.field());
            }
            columns.add(column);
        }

        String id = grid.getAttribute("id");
        int pageSize = intAttr(grid, "pageSize", 10);
        List<Integer> pageSizes = Arrays.stream(attr(grid, "pageSizes", "10,20,50").split(","))
                .map(String::trim).filter(StringUtils::hasText).map(Integer::valueOf).toList();
        List<GridSort> defaultSort = parseDefaultSort(attr(grid, "defaultSort", ""), columns, source);
        String rowKey = attr(grid, "rowKey", "id");

        return new GridDefinition(id, grid.getAttribute("title"), attr(grid, "titleKey", null),
                grid.getAttribute("provider"), grid.getAttribute("service"), rowKey,
                pageSize, pageSizes,
                GridDefinition.SortMode.valueOf(attr(grid, "sortMode", "server").toUpperCase()), defaultSort, attr(grid, "formClass", null), List.copyOf(columns), source);
    }

    private static GridColumn toColumn(Element c) {
        Map<String, String> params = new LinkedHashMap<>();
        NodeList paramNodes = c.getElementsByTagName("param");
        for (int i = 0; i < paramNodes.getLength(); i++) {
            Element p = (Element) paramNodes.item(i);
            params.put(p.getAttribute("name"), p.getAttribute("value"));
        }
        String field = c.getAttribute("field");
        return new GridColumn(
                field,
                c.getAttribute("title"),
                attr(c, "titleKey", null),
                intAttrOrNull(c, "width"),
                intAttrOrNull(c, "minWidth"),
                attr(c, "align", "left"),
                Boolean.parseBoolean(attr(c, "visible", "true")),
                Boolean.parseBoolean(attr(c, "sortable", "false")),
                attr(c, "sortColumn", toSnakeCase(field)),
                Boolean.parseBoolean(attr(c, "editable", "false")),
                attr(c, "editor", "text"),
                c.hasAttribute("required") ? Boolean.valueOf(c.getAttribute("required")) : null,
                intAttrOrNull(c, "maxLength"),
                attr(c, "codeGroup", null),
                attr(c, "formatter", null),
                Map.copyOf(params),
                attr(c, "link", null));
    }

    private static List<GridSort> parseDefaultSort(String spec, List<GridColumn> columns, String source) {
        List<GridSort> sorts = new ArrayList<>();
        for (String part : spec.split(",")) {
            if (!StringUtils.hasText(part)) {
                continue;
            }
            String[] tokens = part.trim().split("\\s+");
            String field = tokens[0];
            boolean asc = tokens.length < 2 || !"desc".equalsIgnoreCase(tokens[1]);
            GridColumn column = columns.stream().filter(c -> c.field().equals(field)).findFirst()
                    .orElseThrow(() -> invalid(source, "defaultSort 의 필드가 컬럼에 없음: " + field));
            if (!column.sortable()) {
                throw invalid(source, "defaultSort 필드는 sortable=\"true\" 여야 함: " + field);
            }
            sorts.add(new GridSort(field, column.sortColumn(), asc));
        }
        return List.copyOf(sorts);
    }

    /** createdAt → created_at */
    static String toSnakeCase(String field) {
        return field.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase();
    }

    private static String attr(Element e, String name, String defaultValue) {
        return e.hasAttribute(name) && !e.getAttribute(name).isBlank() ? e.getAttribute(name) : defaultValue;
    }

    private static int intAttr(Element e, String name, int defaultValue) {
        return e.hasAttribute(name) ? Integer.parseInt(e.getAttribute(name)) : defaultValue;
    }

    private static Integer intAttrOrNull(Element e, String name) {
        return e.hasAttribute(name) ? Integer.valueOf(e.getAttribute(name)) : null;
    }

    private static IllegalStateException invalid(String source, String message) {
        return new IllegalStateException("그리드 정의 오류 (" + source + "): " + message);
    }

    /** 경고도 실패로 처리해서 잘못된 정의가 조용히 넘어가지 않게 한다. */
    private record FailFast(String source) implements ErrorHandler {
        @Override
        public void warning(SAXParseException e) throws SAXException {
            throw e;
        }

        @Override
        public void error(SAXParseException e) throws SAXException {
            throw new SAXException(source + " " + e.getLineNumber() + "행: " + e.getMessage(), e);
        }

        @Override
        public void fatalError(SAXParseException e) throws SAXException {
            error(e);
        }
    }
}
