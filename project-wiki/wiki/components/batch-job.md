# 배치 모니터링 (@BatchJob)

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [../data/schema.md](../data/schema.md), [../config/files.md](../config/files.md), [../architecture/decisions.md](../architecture/decisions.md) ADR-007

## 요약
배치 메서드에 `@BatchJob` 만 붙이면 `BatchMonitorAspect` 가 **시작·종료 시간, 소요 시간, 실행 서버(이름·IP·PID·스레드),
성공 여부, 오류 원인**을 `batch_execution` 에 기록한다. 화면: `/actions/batch-monitor`.

## 빠른 시작

```java
@Component
public class SettlementJob {

    @BatchJob(name = "daily-settlement", description = "일 정산")
    @Scheduled(cron = "${batch.daily-settlement.cron}")
    @Transactional
    public String run() {
        int count = ...;
        return "정산 " + count + "건";       // 반환값 → 실행 결과(최대 500자). void 도 가능
    }
}
```
```properties
# context.properties — 초 분 시 일 월 요일
batch.daily-settlement.cron=0 30 2 * * *
```
위치: `com.example.xiper.{업무}.service` 아래 (Root 컨텍스트 컴포넌트 스캔 대상).

## @BatchJob 속성

| 속성 | 기본값 | 설명 |
|---|---|---|
| `name` | "클래스명.메서드명" | 화면·DB 의 배치 이름. 영문 kebab-case 권장, 바꾸면 이력이 끊긴다 |
| `description` | "" | 화면 표시용 설명 |

## 기록 내용 (batch_execution)

| 컬럼 | 내용 |
|---|---|
| `status` | 시작 시 `RUNNING` → `SUCCESS` / `FAILED`. 실행 중 서버가 죽으면 다음 기동 때 `ABORTED` |
| `class_name`, `method_name` | 실행한 클래스(패키지 포함)와 메서드. 자동으로 채워진다. 2026-12-23 이전 기록은 NULL |
| `start_time`, `end_time`, `duration_ms` | Java 시각 기준, 소요는 nanoTime |
| `server_name`, `server_ip`, `process_id`, `thread_name` | 어느 서버·프로세스·스레드에서 돌았나 |
| `result_message` | 반환값 문자열 |
| `error_message` | cause 체인 한 줄: `IllegalStateException: 동기화 실패 ← ConnectException: Connection refused` (끝이 근본 원인) |
| `error_stack` | 스택 트레이스 (8000자) |

## 동작 규칙
- **가장 바깥**에서 실행 (`@Order(HIGHEST_PRECEDENCE)`): `@Transactional` 이 있으면 커밋 실패까지 실패로 기록.
- 기록은 **REQUIRES_NEW** 트랜잭션 → 배치가 롤백돼도 실패 기록은 남는다.
- 기록 저장이 실패해도(DB 장애) 경고 로그만 남기고 **배치는 실행**한다.
- 예외는 기록 후 **그대로 다시 던진다** (스케줄러 오류 로그 유지).
- 스케줄러 스레드 4개 (`BatchConfig#taskScheduler`, `batch-` 접두사). 종료 시 실행 중 배치를 최대 30초 기다린다.
- `@BatchJob` 은 스케줄러가 아닌 곳(수동 실행 서비스 등)에서 호출해도 기록된다 — 단, **Spring 빈을 통해** 호출할 때만.

## 화면 `/actions/batch-monitor`
- 배치별 현황: 마지막 상태·시작·종료·소요·서버·오류 요약, 최근 24시간 실행/실패 횟수
- 실행 이력: 배치 이름 아래 `클래스.메서드`(마우스를 올리면 패키지까지), 배치·상태 필터, 20건/페이지, 오류 원인 펼치면 스택 트레이스
- "10초마다 새로고침" 체크 (localStorage 유지)

## 주의
- **같은 클래스 안에서 `this.run()` 으로 부르면 기록되지 않는다** (Spring AOP 프록시 우회). 다른 빈에서 호출할 것.
- private/final 메서드에는 적용되지 않는다 (CGLIB 프록시).
- 여러 서버에 배포하면 모든 서버에서 같은 배치가 돈다. 중복 실행 방지(ShedLock 등)는 별도 (roadmap).
  서버 구분은 `server.name` 설정.
- 빨리 확인하려면 cron 을 실행 시 덮어쓴다:
  `mvn jetty:run "-Dbatch.post-statistics.cron=*/15 * * * * *"`

## 샘플 배치

| 이름 | 클래스 | 기본 스케줄 | 내용 |
|---|---|---|---|
| `post-statistics` | `PostStatisticsJob` | 5분마다 | 게시글 수·오늘 글·총 조회수 |
| `external-sync-demo` | `ExternalSyncDemoJob` | 10분마다 | 외부 연동 흉내, `batch.external-sync.fail-rate` 확률로 실패 (데모 — 실제로 바꾸거나 삭제) |
| `batch-history-cleanup` | `BatchHistoryCleanupJob` | 매일 03:00 | `batch.history.retention-days` 이전 이력 삭제 |
| `access-log-cleanup` | `AccessLogCleanupJob` | 매일 03:10 | `access-log.retention-days` 이전 접속 로그 삭제 |

## 구현 위치 / 테스트
- `common/batch/BatchJob.java`, `batch/service/{BatchMonitorAspect,BatchExecutionRecorder,BatchMonitorService}.java`, `batch/mapper/BatchExecutionMapper.java`, `batch/domain/BatchFormats.java`
- `common/config/BatchConfig.java` (`@EnableScheduling`, `@EnableAspectJAutoProxy`, 스케줄러)
- `batch/controller/BatchMonitorController.java`, `templates/batch/monitor.html`
- 테스트: `BatchMonitorAspectTest` 7개 (성공·실패·이름 기본값·기록 실패·비대상·cause 체인·소요 표시)
