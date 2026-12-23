package com.example.xiper.common.config;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.util.ClassUtils;

/**
 * 지원 DB. 별도 설정 키 없이 db.url 의 접두어로 정한다 (URL 과 종류가 어긋날 수 없게).
 * Mapper XML 은 두 DB 가 함께 쓰고, 다른 것은 드라이버와 기동 스크립트(DDL·샘플 데이터)뿐이다.
 */
public enum DbType {

    POSTGRESQL("jdbc:postgresql:", "org.postgresql.Driver", "db/", ";"),
    /**
     * Oracle 12c(12.1) 이상. PL/SQL 블록 안에 ; 가 있어 SQL*Plus 처럼 / 로 문장을 나눈다.
     * 따옴표·주석 밖에서는 / (나눗셈)를 쓰지 말 것. "\\n/" 로 좁히면 Spring 이 끝에 / 를 덧붙여 기동이 실패한다.
     */
    ORACLE("jdbc:oracle:", "oracle.jdbc.OracleDriver", "db/oracle/", "/");

    private final String urlPrefix;
    private final String driverClassName;
    private final String scriptDir;
    private final String scriptSeparator;

    DbType(String urlPrefix, String driverClassName, String scriptDir, String scriptSeparator) {
        this.urlPrefix = urlPrefix;
        this.driverClassName = driverClassName;
        this.scriptDir = scriptDir;
        this.scriptSeparator = scriptSeparator;
    }

    public static DbType fromUrl(String url) {
        for (DbType type : values()) {
            if (url.startsWith(type.urlPrefix)) {
                return type;
            }
        }
        // URL 에 계정이 섞여 있을 수 있어 값은 메시지에 넣지 않는다
        throw new IllegalStateException("지원하지 않는 db.url 입니다 (jdbc:postgresql: 또는 jdbc:oracle: 만 지원).");
    }

    /** 드라이버 클래스 이름. Oracle 드라이버는 -Poracle 로 빌드할 때만 들어가므로 없으면 방법을 알려 준다. */
    public String requireDriver() {
        if (!ClassUtils.isPresent(driverClassName, DbType.class.getClassLoader())) {
            throw new IllegalStateException("JDBC 드라이버가 없습니다: " + driverClassName
                    + (this == ORACLE ? " — Maven 프로필 -Poracle 로 빌드·실행하세요." : ""));
        }
        return driverClassName;
    }

    public Resource script(String fileName) {
        return new ClassPathResource(scriptDir + fileName);
    }

    public String scriptSeparator() {
        return scriptSeparator;
    }

    /** Mapper XML 의 databaseId / _databaseId. 공통 SQL 로 쓸 수 없는 문장이 생길 때만 사용한다. */
    public String databaseId() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
