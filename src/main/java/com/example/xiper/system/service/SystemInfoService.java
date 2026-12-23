package com.example.xiper.system.service;

import com.example.xiper.common.ServerInfo;
import com.example.xiper.common.code.CodeItem;
import com.example.xiper.common.code.CodeService;
import com.example.xiper.common.crypto.ConfigCrypto;
import com.example.xiper.common.grid.GridDefinition;
import com.example.xiper.common.grid.GridRegistry;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import jakarta.servlet.ServletContext;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.RuntimeMXBean;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import javax.sql.DataSource;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.SqlSessionFactory;
import org.springframework.context.MessageSource;
import org.springframework.core.SpringVersion;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;
import org.springframework.stereotype.Service;

/**
 * 시스템 정보 화면(/admin/system) 데이터. 읽기 전용.
 *
 * <p><b>보여 주는 것만 고른다 (허용 목록)</b>
 * <ul>
 *   <li>설정: context.properties 에 있는 키만. 실제 적용 값(시스템 속성·환경 변수 우선)과 출처. 민감한 키는 가림 ({@link Masking})</li>
 *   <li>서버: 버전·메모리·가동 시간·DB 제품·커넥션 풀 수치</li>
 *   <li>메시지·공통코드·그리드 정의·SQL(Mapper) 목록</li>
 * </ul>
 * <p><b>보여 주지 않는 것</b>: 환경 변수 전체, 시스템 속성 전체, JVM 실행 인자(-D 로 비밀번호를 넘기는 경우),
 * 클래스패스·홈 디렉터리 경로, 세션·쿠키.
 */
@Service
public class SystemInfoService {

    static final String CONFIG_FILE = "context.properties";
    private static final String TABULATOR_VERSION = "6.7.1";   // static/vendor/tabulator/6.7.1

    private final ConfigurableEnvironment env;
    private final DataSource dataSource;
    private final ServerInfo server;
    private final MessageSource messageSource;
    private final CodeService codes;
    private final GridRegistry grids;
    private final SqlSessionFactory sqlSessionFactory;
    private final ServletContext servletContext;

    public SystemInfoService(ConfigurableEnvironment env, DataSource dataSource, ServerInfo server,
                             MessageSource messageSource, CodeService codes, GridRegistry grids,
                             SqlSessionFactory sqlSessionFactory, ServletContext servletContext) {
        this.env = env;
        this.dataSource = dataSource;
        this.server = server;
        this.messageSource = messageSource;
        this.codes = codes;
        this.grids = grids;
        this.sqlSessionFactory = sqlSessionFactory;
        this.servletContext = servletContext;
    }

    // ================================================================= 서버 환경

    public record Item(String label, String value) {
    }

    public record Section(String title, List<Item> items) {
    }

    public List<Section> server() {
        List<Section> sections = new ArrayList<>();
        RuntimeMXBean runtime = ManagementFactory.getRuntimeMXBean();
        MemoryMXBean memory = ManagementFactory.getMemoryMXBean();
        Runtime rt = Runtime.getRuntime();

        sections.add(new Section("서버", List.of(
                new Item("서버 이름", server.name()),
                new Item("서버 IP", server.ip()),
                new Item("프로세스 ID", String.valueOf(server.processId())),
                new Item("서블릿 컨테이너", servletContext.getServerInfo()),
                new Item("Servlet API", servletContext.getEffectiveMajorVersion() + "." + servletContext.getEffectiveMinorVersion()),
                new Item("시작 시각", LocalDateTime.ofInstant(Instant.ofEpochMilli(runtime.getStartTime()), ZoneId.systemDefault())
                        .withNano(0).toString().replace('T', ' ')),
                new Item("가동 시간", duration(Duration.ofMillis(runtime.getUptime()))),
                new Item("시간대", ZoneId.systemDefault().getId()),
                new Item("기본 Locale / 문자셋", Locale.getDefault() + " / " + Charset.defaultCharset()))));

        sections.add(new Section("Java · OS", List.of(
                new Item("Java", System.getProperty("java.version") + " (" + System.getProperty("java.vendor") + ")"),
                new Item("JVM", System.getProperty("java.vm.name") + " " + System.getProperty("java.vm.version")),
                new Item("OS", System.getProperty("os.name") + " " + System.getProperty("os.version")
                        + " (" + System.getProperty("os.arch") + ")"),
                new Item("CPU", rt.availableProcessors() + " 코어"),
                new Item("힙 메모리 (사용 / 확보 / 최대)", mb(memory.getHeapMemoryUsage().getUsed()) + " / "
                        + mb(memory.getHeapMemoryUsage().getCommitted()) + " / " + mb(memory.getHeapMemoryUsage().getMax())),
                new Item("힙 외 메모리 사용", mb(memory.getNonHeapMemoryUsage().getUsed())),
                new Item("스레드 (현재 / 최대)", ManagementFactory.getThreadMXBean().getThreadCount() + " / "
                        + ManagementFactory.getThreadMXBean().getPeakThreadCount()),
                new Item("GC", gc()))));

        sections.add(new Section("데이터베이스", database()));

        sections.add(new Section("라이브러리", List.of(
                new Item("Spring Framework", SpringVersion.getVersion()),
                new Item("MyBatis / mybatis-spring", version(org.apache.ibatis.session.SqlSession.class) + " / "
                        + version(org.mybatis.spring.SqlSessionTemplate.class)),
                new Item("Thymeleaf", version(org.thymeleaf.TemplateEngine.class)),
                new Item("Jackson", com.fasterxml.jackson.databind.cfg.PackageVersion.VERSION.toString()),
                new Item("HikariCP", version(HikariDataSource.class, "com.zaxxer", "HikariCP")),
                new Item("Hibernate Validator", version(org.hibernate.validator.HibernateValidator.class)),
                new Item("Tabulator (화면)", TABULATOR_VERSION))));
        return sections;
    }

    private List<Item> database() {
        List<Item> items = new ArrayList<>();
        long started = System.nanoTime();
        try (Connection con = dataSource.getConnection()) {
            DatabaseMetaData meta = con.getMetaData();
            boolean valid = con.isValid(2);
            items.add(new Item("상태", valid ? "정상 (" + (System.nanoTime() - started) / 1_000_000 + "ms)" : "응답 없음"));
            items.add(new Item("제품", meta.getDatabaseProductName() + " " + meta.getDatabaseProductVersion()));
            items.add(new Item("드라이버", meta.getDriverName() + " " + meta.getDriverVersion()));
            items.add(new Item("URL", Masking.inline(meta.getURL())));
            items.add(new Item("접속 계정", meta.getUserName()));
        } catch (Exception e) {
            // 오류 메시지에 접속 정보가 섞일 수 있어 종류만 보인다
            items.add(new Item("상태", "연결 실패 (" + e.getClass().getSimpleName() + ")"));
        }
        if (dataSource instanceof HikariDataSource hikari) {
            HikariPoolMXBean pool = hikari.getHikariPoolMXBean();
            items.add(new Item("커넥션 풀", hikari.getPoolName() + " — 최대 " + hikari.getMaximumPoolSize()));
            if (pool != null) {
                items.add(new Item("풀 (사용 중 / 대기 / 전체 / 연결 대기 스레드)", pool.getActiveConnections() + " / "
                        + pool.getIdleConnections() + " / " + pool.getTotalConnections() + " / "
                        + pool.getThreadsAwaitingConnection()));
            }
        }
        return items;
    }

    // ================================================================= 설정

    /**
     * @param fileValue context.properties 에 적힌 값 (가림 적용)
     * @param value     실제 적용 값 (시스템 속성·환경 변수가 있으면 그 값, 가림 적용)
     * @param source    값의 출처
     * @param overridden 파일 값과 다른 출처에서 왔는가
     */
    public record ConfigEntry(String key, String value, String fileValue, String source, boolean overridden,
                              boolean masked, boolean encrypted, String description) {
    }

    public List<ConfigEntry> config() {
        List<ConfigEntry> list = new ArrayList<>();
        for (Map.Entry<String, String[]> e : readConfigFile().entrySet()) {
            String key = e.getKey();
            String fileValue = e.getValue()[0];
            String description = e.getValue()[1];
            String source = sourceOf(key);
            boolean overridden = !source.equals(CONFIG_FILE);
            boolean encrypted = ConfigCrypto.isEncrypted(fileValue);
            if (encrypted && !overridden) {
                // 암호화된 값은 복호화하지 않는다 (화면에 평문이 나올 길 자체를 만들지 않음)
                list.add(new ConfigEntry(key, Masking.MASK, Masking.MASK, source, false, true, true, description));
                continue;
            }
            String effective;
            try {
                effective = env.getProperty(key);
            } catch (IllegalArgumentException | IllegalStateException unresolved) {   // ${…} 를 못 풀거나 복호화 실패
                effective = fileValue;
            }
            list.add(new ConfigEntry(key, Masking.value(key, effective),
                    encrypted ? Masking.MASK : Masking.value(key, fileValue), source,
                    overridden, Masking.isSensitiveKey(key) || encrypted, encrypted, description));
        }
        return list;
    }

    /** 키 → [값, 바로 위 주석]. 파일 순서 유지. 주석은 설정 설명으로 보여 준다. */
    protected Map<String, String[]> readConfigFile() {
        Map<String, String[]> result = new LinkedHashMap<>();
        Resource resource = new ClassPathResource(CONFIG_FILE);
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            List<String> comments = new ArrayList<>();
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    comments.clear();
                } else if (trimmed.startsWith("#") || trimmed.startsWith("!")) {
                    String text = trimmed.replaceFirst("^[#!]+\\s?", "");
                    if (!text.matches("-{3,}")) {
                        comments.add(text);
                    }
                } else {
                    int i = indexOfSeparator(trimmed);
                    String key = (i < 0 ? trimmed : trimmed.substring(0, i)).trim();
                    String value = i < 0 ? "" : trimmed.substring(i + 1).trim();
                    result.put(key, new String[]{value, String.join(" ", comments)});
                    comments.clear();
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException(CONFIG_FILE + " 읽기 실패", e);
        }
        return result;
    }

    private static int indexOfSeparator(String line) {
        int eq = line.indexOf('=');
        int colon = line.indexOf(':');
        if (eq < 0) {
            return colon;
        }
        return colon < 0 ? eq : Math.min(eq, colon);
    }

    /** 값을 실제로 준 곳 (Spring 우선순위: 시스템 속성 → 환경 변수 → context.properties). */
    String sourceOf(String key) {
        for (PropertySource<?> ps : env.getPropertySources()) {
            if (ps.containsProperty(key)) {
                String name = ps.getName();
                if (name.equals("systemProperties")) {
                    return "시스템 속성 (-D" + key + ")";
                }
                if (name.equals("systemEnvironment")) {
                    return "환경 변수 (" + key.toUpperCase(Locale.ROOT).replace('.', '_').replace('-', '_') + ")";
                }
                if (name.contains(CONFIG_FILE)) {
                    return CONFIG_FILE;
                }
                return name;
            }
        }
        return CONFIG_FILE;
    }

    // ================================================================= 메시지

    public record MessageEntry(String key, String ko, String en, boolean missingEn, boolean missingKo) {
    }

    public List<MessageEntry> messages() {
        Properties ko = load("messages.properties");
        Properties en = load("messages_en.properties");
        Set<String> keys = new TreeSet<>(ko.stringPropertyNames());
        keys.addAll(en.stringPropertyNames());
        List<MessageEntry> list = new ArrayList<>();
        for (String key : keys) {
            String k = ko.getProperty(key);
            String e = en.getProperty(key);
            list.add(new MessageEntry(key, k, e, e == null, k == null));
        }
        return list;
    }

    private static Properties load(String file) {
        try {
            return PropertiesLoaderUtils.loadProperties(new EncodedResource(new ClassPathResource(file), StandardCharsets.UTF_8));
        } catch (IOException e) {
            return new Properties();   // 언어 파일이 없으면 전부 "누락" 으로 보인다
        }
    }

    // ================================================================= 공통코드 · 그리드 · SQL

    public record CodeEntry(String group, String value, String ko, String en) {
    }

    public List<CodeEntry> codes() {
        List<CodeEntry> list = new ArrayList<>();
        for (String group : codes.groupNames()) {
            for (CodeItem item : codes.raw(group)) {
                String key = "code." + group + "." + item.value();
                list.add(new CodeEntry(group, item.value(),
                        messageSource.getMessage(key, null, item.label(), Locale.KOREAN),
                        messageSource.getMessage(key, null, item.label(), Locale.ENGLISH)));
            }
        }
        return list;
    }

    public record GridEntry(String id, String title, String service, String provider, String sortMode, String defaultSort,
                            int pageSize, int columns, String source) {
    }

    public List<GridEntry> grids() {
        Collection<GridDefinition> all = grids.all();
        return all.stream()
                .sorted(Comparator.comparing(GridDefinition::id))
                .map(g -> new GridEntry(g.id(), g.title(), g.service(), g.provider(), String.valueOf(g.sortMode()),
                        g.defaultSort().stream().map(o -> o.field() + " " + o.direction())
                                .collect(java.util.stream.Collectors.joining(", ")), g.pageSize(), g.columns().size(), fileName(String.valueOf(g.source()))))
                .toList();
    }

    public record SqlEntry(String id, String type, String resource) {
    }

    /** MyBatis 에 등록된 SQL (Mapper 메서드). SQL 본문은 보이지 않는다 — 위치만. */
    public List<SqlEntry> sqls() {
        Set<String> seen = new LinkedHashSet<>();
        List<SqlEntry> list = new ArrayList<>();
        for (Object o : sqlSessionFactory.getConfiguration().getMappedStatements()) {
            if (!(o instanceof MappedStatement ms) || !ms.getId().contains(".") || !seen.add(ms.getId())) {
                continue;   // MyBatis 는 짧은 이름 별칭도 같은 목록에 넣는다
            }
            list.add(new SqlEntry(ms.getId(), ms.getSqlCommandType().name(), fileName(ms.getResource())));
        }
        list.sort(Comparator.comparing(SqlEntry::id));
        return list;
    }

    // ================================================================= 도구

    /** 경로는 파일 이름만 (서버 디렉터리 구조를 드러내지 않게). */
    private static String fileName(String path) {
        if (path == null) {
            return "-";
        }
        String p = path.replace('\\', '/').replaceAll("[\\[\\]]", "");
        int i = p.lastIndexOf('/');
        return i < 0 ? p : p.substring(i + 1);
    }

    private static String version(Class<?> type) {
        Package p = type.getPackage();
        String v = p == null ? null : p.getImplementationVersion();
        return v == null ? "-" : v;
    }

    /** MANIFEST 에 버전이 없는 jar 는 Maven 이 넣어 둔 pom.properties 에서. */
    private static String version(Class<?> type, String groupId, String artifactId) {
        String v = version(type);
        if (!v.equals("-")) {
            return v;
        }
        try (var in = type.getResourceAsStream("/META-INF/maven/" + groupId + "/" + artifactId + "/pom.properties")) {
            if (in == null) {
                return "-";
            }
            Properties props = new Properties();
            props.load(in);
            return props.getProperty("version", "-");
        } catch (IOException e) {
            return "-";
        }
    }

    private static String mb(long bytes) {
        return bytes < 0 ? "-" : (bytes / (1024 * 1024)) + " MB";
    }

    private static String gc() {
        StringBuilder sb = new StringBuilder();
        ManagementFactory.getGarbageCollectorMXBeans().forEach(gc -> {
            if (!sb.isEmpty()) {
                sb.append(", ");
            }
            sb.append(gc.getName()).append(' ').append(gc.getCollectionCount()).append("회/")
                    .append(gc.getCollectionTime()).append("ms");
        });
        return sb.toString();
    }

    static String duration(Duration d) {
        long days = d.toDays();
        return (days > 0 ? days + "일 " : "") + d.toHoursPart() + "시간 " + d.toMinutesPart() + "분";
    }
}
