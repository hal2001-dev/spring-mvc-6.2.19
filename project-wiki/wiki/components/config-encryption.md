# 설정 값 암호화 (context.properties `ENC(...)`)

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [../config/files.md](../config/files.md), [system-info.md](system-info.md), [security.md](security.md), ADR-020

## 요약
`context.properties` 에 비밀번호 등을 **`키=ENC(v1:…)`** 로 적으면 기동 시 복호화된다. 코드는 그대로 (`@Value`, `env.getProperty`).
AES-256-GCM + PBKDF2. **마스터 비밀번호는 환경 변수 `BOARD_CONFIG_KEY`** (또는 `-Dboard.config.key`) — 파일·소스·로그에 두지 않는다.

## 빠른 시작
```sh
mvn -q compile                                         # target/classes 에 도구 포함
export BOARD_CONFIG_KEY='서버별 마스터 비밀번호(8자 이상)'
java -cp target/classes com.example.xiper.common.crypto.ConfigCrypto encrypt
암호화할 값: ********                                   # 입력이 화면에 안 보인다 (파이프 입력도 가능)
ENC(v1:nqV35005UVGfwoGm...)
```
```properties
db.password=ENC(v1:nqV35005UVGfwoGm...)
```
```sh
BOARD_CONFIG_KEY='…' mvn jetty:run          # 또는 서비스 설정(systemd Environment=, 권한 600 파일)
```
확인용 복호화: `… ConfigCrypto decrypt` (운영 서버에서는 쓰지 말 것 — 평문이 터미널에 나온다).

## 동작 규칙
| 상황 | 결과 |
|---|---|
| `ENC(...)` + 키 있음 | 값을 처음 읽을 때 복호화, 메모리에만 보관 (로그 없음) |
| `ENC(...)` + 키 없음 | **기동 실패**: `설정 'db.password' 복호화 실패: … 환경 변수 BOARD_CONFIG_KEY …` |
| 키가 다름 / 값 위조·잘림 | 기동 실패 "마스터 비밀번호가 다르거나 값이 손상" (GCM 태그 검증) |
| `ENC(` 로 시작하지 않는 값 | 그대로 (평문·암호화 섞어 써도 됨) |
| 시스템 속성·환경 변수로 덮어쓴 값 | 복호화하지 않는다 (비밀 관리 도구가 넣는 값이라 평문 전제) |
| 시스템 정보 화면 | "암호화됨" 배지 + `******`. **복호화하지 않는다** |

## 방식
| 항목 | 값 |
|---|---|
| 암호 | AES-256-GCM (128bit 태그 → 위조 검출) |
| 키 | PBKDF2-HMAC-SHA256, 600,000회, 값마다 무작위 salt 16B |
| IV | 값마다 무작위 12B → 같은 값도 매번 다른 암호문 |
| 형식 | `ENC(v1:base64(salt ‖ iv ‖ 암호문+태그))` — `v1` 은 방식 변경 시 구분 |
| 의존성 | 없음 (JDK `javax.crypto`) |
복호화 비용: 값 하나 수백 ms (PBKDF2). 기동 시 몇 개뿐이라 문제없다 — 요청 처리 중에 복호화하는 설정은 만들지 않는다.

## 주의
- 마스터 비밀번호를 잃으면 복호화 불가 → 원래 값으로 다시 암호화해야 한다. **서버 환경별 보관 위치를 운영 문서에 기록**
- 키 변경(교체): 새 키로 모든 `ENC` 값을 다시 만든 뒤 배포와 함께 환경 변수 교체
- `ENC` 값은 **서버(환경)별로 다르게** — 개발 키로 만든 값을 운영에 넣지 않는다
- 셸 명령행 인자로 평문을 넘기지 않는다 (`encrypt 비밀번호` 형식은 지원하지 않음 — ps·history 노출)
- 개발 DB 비밀번호(board)는 공개 값이라 평문. 운영 값은 `ENC` 또는 환경 변수 `DB_PASSWORD`
- Jasypt 를 쓰지 않은 이유: 2019 이후 갱신 없음, Spring 연동 모듈은 Boot 전용 (ADR-020)

## 구현 위치 / 테스트
- `common/crypto/ConfigCrypto` (암복호화 + 명령행 도구), `common/crypto/EncryptablePropertySourceFactory` (`@PropertySource(factory=…)`, RootConfig)
- `ConfigCryptoTest` 4 (왕복·매번 다른 암호문, 키 불일치·위조·형식·짧은 키, 파일 값 지연 복호화·키 없음 오류, 시스템 정보 미복호화)
- 실측 2026-12-22: db.password 를 ENC 로 바꿔 키 없이 기동 → 실패 메시지, 키 넣고 기동 → DB 조회 정상, 화면 `******`·암호화됨, 로그에 ENC·키 없음
