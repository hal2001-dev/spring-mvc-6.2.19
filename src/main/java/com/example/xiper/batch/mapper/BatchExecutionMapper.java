package com.example.xiper.batch.mapper;

import com.example.xiper.batch.domain.BatchExecution;
import com.example.xiper.batch.domain.BatchJobSummary;
import com.example.xiper.batch.domain.BatchStatus;
import com.example.xiper.common.sql.GeneratedKey;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** batch_execution 테이블. SQL 은 resources/mapper/BatchExecutionMapper.xml. */
@Mapper
public interface BatchExecutionMapper {

    /** RUNNING 으로 시작 기록 → 생성된 id. */
    default long insertRunning(String jobName, String description, String className, String methodName,
                               String serverName, String serverIp, long processId, String threadName, LocalDateTime startTime) {
        GeneratedKey key = new GeneratedKey();
        insertRunningRow(jobName, description, className, methodName, serverName, serverIp, processId, threadName,
                startTime, key);
        return key.getId();
    }

    /** {@link #insertRunning} 의 SQL. 생성된 id 는 key 에 담긴다. */
    int insertRunningRow(@Param("jobName") String jobName,
                         @Param("description") String description,
                         @Param("className") String className,
                         @Param("methodName") String methodName,
                         @Param("serverName") String serverName,
                         @Param("serverIp") String serverIp,
                         @Param("processId") long processId,
                         @Param("threadName") String threadName,
                         @Param("startTime") LocalDateTime startTime,
                         @Param("key") GeneratedKey key);

    void finish(@Param("id") long id,
                @Param("status") BatchStatus status,
                @Param("endTime") LocalDateTime endTime,
                @Param("durationMs") long durationMs,
                @Param("resultMessage") String resultMessage,
                @Param("errorMessage") String errorMessage,
                @Param("errorStack") String errorStack);

    /** 이 서버에서 RUNNING 으로 남아 있는 기록(= 실행 중 서버 종료)을 ABORTED 로 바꾼다. */
    int markAborted(@Param("serverName") String serverName, @Param("endTime") LocalDateTime endTime,
                    @Param("reason") String reason);

    List<BatchJobSummary> findSummaries(@Param("since") LocalDateTime since);

    List<BatchExecution> search(@Param("jobName") String jobName, @Param("status") BatchStatus status,
                                @Param("offset") int offset, @Param("limit") int limit);

    long count(@Param("jobName") String jobName, @Param("status") BatchStatus status);

    List<String> findJobNames();

    int deleteOlderThan(@Param("before") LocalDateTime before);
}
