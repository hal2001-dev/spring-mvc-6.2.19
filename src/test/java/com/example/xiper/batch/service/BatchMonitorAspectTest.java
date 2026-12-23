package com.example.xiper.batch.service;

import com.example.xiper.batch.domain.BatchFormats;
import com.example.xiper.common.ServerInfo;
import com.example.xiper.common.batch.BatchJob;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.io.IOException;
import java.net.ConnectException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.core.env.StandardEnvironment;

class BatchMonitorAspectTest {

    /** 테스트용 배치 */
    static class SampleJobs {
        @BatchJob(name = "ok-job", description = "정상")
        public String ok() { return "처리 10건"; }

        @BatchJob
        public void unnamed() { }

        @BatchJob(name = "fail-job")
        public void fail() throws IOException {
            throw new IllegalStateException("동기화 실패", new ConnectException("Connection refused"));
        }

        public void notBatch() { }
    }

    BatchExecutionRecorder recorder;
    SampleJobs jobs;

    @BeforeEach
    void setUp() {
        recorder = mock(BatchExecutionRecorder.class);
        given(recorder.server()).willReturn(new ServerInfo(new StandardEnvironment()));
        AspectJProxyFactory factory = new AspectJProxyFactory(new SampleJobs());
        factory.setProxyTargetClass(true);
        factory.addAspect(new BatchMonitorAspect(recorder));
        jobs = factory.getProxy();
    }

    @Test
    void 성공하면_시작과_성공을_기록하고_결과를_넘긴다() {
        given(recorder.start(eq("ok-job"), eq("정상"), eq(SampleJobs.class.getName()), eq("ok"), any())).willReturn(1L);

        assertThat(jobs.ok()).isEqualTo("처리 10건");

        verify(recorder).success(eq(1L), any(), anyLong(), eq("처리 10건"));
        verify(recorder, never()).failure(any(), any(), anyLong(), any());
    }

    @Test
    void 실패하면_실패를_기록하고_예외를_그대로_다시_던진다() {
        given(recorder.start(eq("fail-job"), any(), any(), any(), any())).willReturn(2L);

        assertThatThrownBy(() -> jobs.fail())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("동기화 실패");

        verify(recorder).failure(eq(2L), any(), anyLong(), any(IllegalStateException.class));
        verify(recorder, never()).success(any(), any(), anyLong(), any());
    }

    @Test
    void 이름이_없으면_클래스명_메서드명() {
        jobs.unnamed();
        verify(recorder).start(eq("SampleJobs.unnamed"), eq(""), eq(SampleJobs.class.getName()), eq("unnamed"), any());
    }

    @Test
    void 기록_저장에_실패해도_배치는_실행된다() {
        given(recorder.start(any(), any(), any(), any(), any())).willReturn(null);

        assertThat(jobs.ok()).isEqualTo("처리 10건");
        verify(recorder).success(isNull(), any(), anyLong(), same("처리 10건"));
    }

    @Test
    void BatchJob_이_없는_메서드는_기록하지_않는다() {
        jobs.notBatch();
        verify(recorder, never()).start(any(), any(), any(), any(), any());
    }

    @Test
    void 오류_원인은_cause_체인을_모두_보여준다() {
        Exception e = new IllegalStateException("동기화 실패", new ConnectException("Connection refused"));
        assertThat(BatchFormats.errorMessage(e))
                .isEqualTo("IllegalStateException: 동기화 실패 ← ConnectException: Connection refused");
    }

    @Test
    void 소요시간_표시() {
        assertThat(BatchFormats.duration(850L)).isEqualTo("850ms");
        assertThat(BatchFormats.duration(1500L)).isEqualTo("1.5초");
        assertThat(BatchFormats.duration(125_000L)).isEqualTo("2분 5초");
        assertThat(BatchFormats.duration(null)).isEqualTo("-");
    }
}
