package com.example.xiper.access.mapper;

import com.example.xiper.access.domain.AccessLog;
import com.example.xiper.access.domain.AccessLogSearch;
import com.example.xiper.access.domain.AccessStats;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** access_log 테이블. SQL 은 resources/mapper/AccessLogMapper.xml. */
@Mapper
public interface AccessLogMapper {

    void insert(@Param("log") AccessLog log);

    AccessStats.Overview overview(@Param("since") LocalDateTime since);

    List<AccessStats.Endpoint> slowEndpoints(@Param("since") LocalDateTime since, @Param("limit") int limit);

    List<AccessStats.Session> sessions(@Param("since") LocalDateTime since, @Param("limit") int limit);

    /** 검색 조건은 XML 의 동적 SQL(<where><if>)로 — 값이 있는 조건만 AND 로 붙는다. */
    List<AccessLog> search(@Param("search") AccessLogSearch search, @Param("offset") int offset, @Param("limit") int limit);

    long count(@Param("search") AccessLogSearch search);

    int deleteOlderThan(@Param("before") LocalDateTime before);
}
