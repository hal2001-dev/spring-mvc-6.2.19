package com.example.board.batch.job;

import com.example.board.batch.BatchJob;
import java.time.LocalDate;
import java.util.Map;
import com.example.board.mapper.PostMapper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 샘플 배치 1: 게시글 통계 집계 (정상 동작 예). */
@Component
public class PostStatisticsJob {

    private final PostMapper postMapper;

    public PostStatisticsJob(PostMapper postMapper) {
        this.postMapper = postMapper;
    }

    @BatchJob(name = "post-statistics", description = "게시글 통계 집계")
    @Scheduled(cron = "${batch.post-statistics.cron}")
    public String run() {
        Map<String, Object> row = postMapper.statistics(LocalDate.now().atStartOfDay());
        return "게시글 %s건 (오늘 %s건), 총 조회수 %s".formatted(row.get("total"), row.get("today"), row.get("views"));
    }
}
