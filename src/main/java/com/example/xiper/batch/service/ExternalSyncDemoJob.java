package com.example.xiper.batch.service;

import com.example.xiper.common.batch.BatchJob;
import java.net.ConnectException;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 샘플 배치 2: 외부 시스템 연동을 흉내 낸 데모.
 * batch.external-sync.fail-rate 확률로 실패해서 실패 기록·오류 원인 화면을 확인할 수 있다.
 * 실제 연동 코드로 바꾸거나 삭제해서 쓴다.
 */
@Component
public class ExternalSyncDemoJob {

    private final double failRate;

    public ExternalSyncDemoJob(@Value("${batch.external-sync.fail-rate:0.3}") double failRate) {
        this.failRate = failRate;
    }

    @BatchJob(name = "external-sync-demo", description = "외부 시스템 연동 (실패 데모)")
    @Scheduled(cron = "${batch.external-sync.cron}")
    public String run() throws InterruptedException {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Thread.sleep(random.nextLong(300, 1500)); // 처리 시간 흉내

        if (random.nextDouble() < failRate) {
            throw new IllegalStateException("주문 데이터 동기화 실패",
                    new ConnectException("Connection refused: partner-api.example.com:443"));
        }
        return "동기화 " + random.nextInt(10, 100) + "건";
    }
}
