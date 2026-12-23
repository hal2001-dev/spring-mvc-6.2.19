package com.example.xiper.common.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.xiper.common.exception.BusinessException;
import org.junit.jupiter.api.Test;

class TaskProgressRegistryTest {

    private final TaskProgressRegistry registry = new TaskProgressRegistry();

    @Test
    void 진행_완료_실패() {
        String id = registry.start("hong", "시작");
        registry.update(id, 150, "거의");
        assertThat(registry.get(id, "hong").percent()).isEqualTo(99);   // 완료 전에는 100 이 되지 않음
        registry.done(id, "끝");
        assertThat(registry.get(id, "hong")).extracting(TaskProgress::percent, TaskProgress::status)
                .containsExactly(100, "DONE");

        String failed = registry.start("hong", "시작");
        registry.update(failed, 60, "…");
        registry.fail(failed, "오류");
        assertThat(registry.get(failed, "hong")).extracting(TaskProgress::percent, TaskProgress::status)
                .containsExactly(60, "FAILED");
    }

    @Test
    void 다른_사용자의_작업은_보이지_않는다() {
        String id = registry.start("hong", "시작");
        assertThatThrownBy(() -> registry.get(id, "kim")).isInstanceOf(BusinessException.class);
    }
}
