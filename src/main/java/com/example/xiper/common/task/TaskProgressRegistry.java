package com.example.xiper.common.task;

import com.example.xiper.common.exception.BusinessException;
import com.example.xiper.common.exception.ErrorCode;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 오래 걸리는 작업의 진행률 보관소 (서버 메모리). 작업 쪽은 update(), 화면은 GET 으로 폴링.
 * <p>
 * 서버 여러 대면 다른 서버로 간 폴링은 작업을 못 찾는다 → 그때는 DB 테이블이나 Redis 로 바꾼다
 * (메서드 그대로, 저장소만 교체).
 */
@Component
public class TaskProgressRegistry {

    private static final Duration KEEP = Duration.ofMinutes(10);

    private record Entry(TaskProgress progress, String owner, Instant updatedAt) {
    }

    private final Map<String, Entry> tasks = new ConcurrentHashMap<>();

    public String start(String owner, String message) {
        String id = UUID.randomUUID().toString();
        tasks.put(id, new Entry(new TaskProgress(id, 0, "RUNNING", message), owner, Instant.now()));
        return id;
    }

    public void update(String id, int percent, String message) {
        put(id, new TaskProgress(id, Math.max(0, Math.min(99, percent)), "RUNNING", message));
    }

    public void done(String id, String message) {
        put(id, new TaskProgress(id, 100, "DONE", message));
    }

    public void fail(String id, String message) {
        Entry e = tasks.get(id);
        put(id, new TaskProgress(id, e == null ? 0 : e.progress().percent(), "FAILED", message));
    }

    /** 다른 사용자의 작업 id 를 넣어 봐도 보이지 않는다. */
    public TaskProgress get(String id, String owner) {
        Entry e = tasks.get(id);
        if (e == null || !e.owner().equals(owner)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "task id=" + id + " 없음 또는 다른 사용자");
        }
        return e.progress();
    }

    private void put(String id, TaskProgress progress) {
        tasks.computeIfPresent(id, (k, e) -> new Entry(progress, e.owner(), Instant.now()));
    }

    /** 끝나고 10분 지난 항목 정리. */
    @Scheduled(fixedDelay = 60_000)
    public void cleanup() {
        Instant limit = Instant.now().minus(KEEP);
        tasks.entrySet().removeIf(e -> e.getValue().updatedAt().isBefore(limit));
    }
}
