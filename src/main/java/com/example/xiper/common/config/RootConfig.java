package com.example.xiper.common.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.session.AutoMappingUnknownColumnBehavior;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.type.JdbcType;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.PropertySource;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.DataSourceInitializer;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

/**
 * Root ApplicationContext: DataSource, MyBatis, 트랜잭션, Service/Mapper 빈.
 * 설정값은 기본 설정 파일 context.properties(classpath 루트)에서 읽으며, 같은 키의 시스템 속성(-Ddb.url=...)
 * 이나 환경 변수(DB_URL=...)가 있으면 그 값이 우선한다.
 */
@Configuration
@EnableTransactionManagement
// ENC(...) 값은 기동 시 복호화 (마스터 비밀번호: 환경 변수 BOARD_CONFIG_KEY). ConfigCrypto 참고
@PropertySource(value = "classpath:context.properties", encoding = "UTF-8",
        factory = com.example.xiper.common.crypto.EncryptablePropertySourceFactory.class)
@Import(BatchConfig.class)
// MyBatis: @Mapper 가 붙은 인터페이스만 Mapper 빈으로 (다른 인터페이스를 실수로 Mapper 로 만들지 않게)
@MapperScan(basePackages = "com.example.xiper", annotationClass = Mapper.class)
// Controller·ControllerAdvice 는 WebConfig(Servlet 컨텍스트) 담당.
// @Configuration 도 제외해야 WebConfig 가 Root 컨텍스트에 중복 등록되지 않는다.
@ComponentScan(basePackages = "com.example.xiper",
        excludeFilters = @ComponentScan.Filter({Controller.class, ControllerAdvice.class, Configuration.class}))
public class RootConfig {

    @Bean(destroyMethod = "close")
    public HikariDataSource dataSource(Environment env) {
        String url = env.getRequiredProperty("db.url");
        HikariConfig config = new HikariConfig();
        config.setDriverClassName(DbType.fromUrl(url).requireDriver());
        config.setJdbcUrl(url);
        config.setUsername(env.getRequiredProperty("db.username"));
        config.setPassword(env.getRequiredProperty("db.password"));
        config.setMaximumPoolSize(env.getProperty("db.pool-size", Integer.class, 10));
        config.setPoolName("board-pool");
        return new HikariDataSource(config);
    }

    /** messages.properties (검증·바인딩 메시지). 이름이 messageSource 여야 컨텍스트가 사용한다. */
    @Bean
    public MessageSource messageSource() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("messages");
        source.setDefaultEncoding("UTF-8");
        source.setFallbackToSystemLocale(false);
        return source;
    }

    /**
     * MyBatis. SQL 은 classpath:mapper 폴더 아래 *.xml (namespace = Mapper 인터페이스 이름).
     * 트랜잭션은 Spring(@Transactional + DataSourceTransactionManager)이 관리한다 — SqlSession 을 직접 열거나 commit 하지 않는다.
     */
    @Bean
    public SqlSessionFactory sqlSessionFactory(DataSource dataSource, Environment env) throws Exception {
        org.apache.ibatis.session.Configuration config = new org.apache.ibatis.session.Configuration();
        DbType dbType = DbType.fromUrl(env.getRequiredProperty("db.url"));
        config.setDatabaseId(dbType.databaseId());            // XML 에서 databaseId="oracle" 로 구분할 수 있게
        if (dbType == DbType.ORACLE) {
            config.setJdbcTypeForNull(JdbcType.NULL);         // 기본값 OTHER 로 null 을 넣으면 ORA-17004 (잘못된 열 유형)
        }
        config.setMapUnderscoreToCamelCase(true);             // view_count → viewCount
        config.setArgNameBasedConstructorAutoMapping(true);   // record 는 생성자 인자 이름으로 매핑
        // 결과에 매핑할 곳 없는 컬럼이 있으면 경고 (오타·SELECT * 감지). 개발 중 놓치지 않게 WARNING
        config.setAutoMappingUnknownColumnBehavior(AutoMappingUnknownColumnBehavior.WARNING);
        config.setDefaultStatementTimeout(env.getProperty("db.statement-timeout-seconds", Integer.class, 30));
        config.setDefaultFetchSize(env.getProperty("db.fetch-size", Integer.class, 500));

        SqlSessionFactoryBean factory = new SqlSessionFactoryBean();
        factory.setDataSource(dataSource);
        factory.setConfiguration(config);
        factory.setTypeAliasesPackage("com.example.xiper.*.domain");   // resultType="Post" (그 외는 전체 이름)
        factory.setMapperLocations(new PathMatchingResourcePatternResolver().getResources("classpath*:mapper/**/*.xml"));
        return factory.getObject();
    }

    @Bean
    public PlatformTransactionManager transactionManager(DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }

    /** 기동 시 schema.sql / data.sql 실행 (PostgreSQL 은 db/, Oracle 은 db/oracle/. 테이블이 없을 때만 생성, 비어 있을 때만 샘플 입력). */
    @Bean
    public DataSourceInitializer dataSourceInitializer(DataSource dataSource, Environment env) {
        DbType dbType = DbType.fromUrl(env.getRequiredProperty("db.url"));
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator(
                dbType.script("schema.sql"), dbType.script("data.sql"));
        populator.setSeparator(dbType.scriptSeparator());
        populator.setSqlScriptEncoding("UTF-8");

        DataSourceInitializer initializer = new DataSourceInitializer();
        initializer.setDataSource(dataSource);
        initializer.setDatabasePopulator(populator);
        initializer.setEnabled(env.getProperty("db.init.enabled", Boolean.class, true));
        return initializer;
    }

    /** 서비스 계층에서 쓰는 Bean Validation (그리드 셀 수정 검증). 메시지는 messages.properties 를 따른다. */
    @Bean
    public LocalValidatorFactoryBean validator(MessageSource messageSource) {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.setValidationMessageSource(messageSource);
        return validator;
    }
}
