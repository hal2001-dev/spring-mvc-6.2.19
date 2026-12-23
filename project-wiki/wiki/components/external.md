# 외부 연동 (HTTP · SFTP · FTP)

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [batch-job.md](batch-job.md), [exception.md](exception.md), [config-encryption.md](config-encryption.md), [../config/files.md](../config/files.md), ADR-025, ADR-026

## 요약
다른 시스템의 HTTP API 호출은 `HttpApiClient`, 파일 송수신은 `SftpClient`(SSH, 보통 22번) 또는 `FtpClient`(FTP·FTPS, 보통 21번). 접속 정보는 `context.properties` 에 **이름별로** 두고 코드는 이름으로 꺼낸다.
실패는 모두 `ExternalException`(`BusinessException`) — 잡지 않으면 화면·JSON 은 502/504, 배치는 실패로 기록된다.

## HTTP
```properties
http.partner.base-url=https://partner-api.example.com/v1
http.partner.token=ENC(v1:...)
```
```java
@Component
public class OrderSyncJob {
    private final HttpApiClient partner;
    public OrderSyncJob(HttpApiClients clients) { this.partner = clients.get("partner"); }   // 설정이 없으면 기동 실패

    void sync(long id) {
        Order order = partner.get("/orders/{id}", Order.class, id);
        List<Order> list = partner.get("/orders?from={from}", new ParameterizedTypeReference<>() {}, "2026-12-01");
        Result result = partner.post("/orders", order, Result.class);      // 객체 → JSON, MultiValueMap → form
        partner.download("/files/{id}", Path.of("/data/a.pdf"), id);
    }
}
```
| 메서드 | 설명 |
|---|---|
| `get(uri, 타입, 값…)` | 타입은 `Class` 또는 `ParameterizedTypeReference`(목록) |
| `post` · `put` · `patch(uri, body, 타입, 값…)` | 응답이 필요 없으면 `Void.class` |
| `delete(uri, 값…)` | |
| `download(uri, Path, 값…)` | 메모리에 올리지 않고 파일로 |
| `restClient()` | 요청별 헤더 등 특수한 경우 (로그·재시도·연결 오류 변환 없음) |

| 설정 `http.{이름}.` | 기본 | |
|---|---|---|
| `base-url` | 필수 | |
| `token` / `username`, `password` | 없음 | Bearer / Basic |
| `connect-timeout-seconds` · `read-timeout-seconds` | 5 · 30 | |
| `retry-count` | 0 | GET 이 연결 실패·시간 초과·502·503·504 일 때만 |

- 값은 이어 붙이지 말고 `{자리표시}` 로. 자동 인코딩되고 로그에는 `/orders/{id}` 만 남는다.
- `uri` 는 `/` 로 시작하는 경로만 받고 리다이렉트를 따라가지 않는다 — 인증 정보가 다른 서버로 가지 않게.
- 오류: `HttpApiException#getStatus()`(응답을 못 받았으면 0), `getBody()`(앞 8KB). 본문은 개인정보가 있을 수 있어 메시지·로그에 넣지 않는다.

## SFTP
```properties
sftp.bank.host=sftp.example.com
sftp.bank.username=xiper
sftp.bank.password=ENC(v1:...)
sftp.bank.host-key-fingerprint=SHA256:...
```
```java
SftpClient bank = clients.get("bank");                    // SftpClients 주입
bank.upload(Path.of("/data/a.csv"), "/in/a.csv");          // 호출마다 접속하고 끊는다

bank.execute(s -> {                                        // 여러 작업을 접속 한 번으로
    for (RemoteFile f : s.list("/out")) {
        if (f.directory()) continue;
        s.download(f.path(), dir.resolve(f.name()));
        s.move(f.path(), "/done/" + f.name());
    }
    return null;
});
```
메서드: `upload(Path|InputStream, 원격)`, `download(원격, Path)`, `list(폴더)`, `exists`, `delete`(파일만), `move`, `mkdirs`.

| 설정 `sftp.{이름}.` | 기본 | |
|---|---|---|
| `host`, `username` | 필수 | |
| `password` 또는 `private-key-file`(+ `private-key-password`) | 하나 필수 | |
| `host-key-fingerprint` 또는 `known-hosts-file` | 하나 필수 | 지문은 쉼표로 여러 개 |
| `port` · `connect-timeout-seconds` · `read-timeout-seconds` | 22 · 10 · 60 | |

- **호스트 키 확인은 끌 수 없다.** 다르면 비밀번호를 보내기 전에 중단한다. 지문은 `ssh-keyscan 호스트 | ssh-keygen -lf -` 로 보고 **상대 기관에 맞는 값인지 확인**한 뒤 적는다. 키가 여러 종류면 쉼표로 모두 적는다.
  예전 `ssh-keygen` 이라 `-: No such file or directory` 가 나오면:
  ```bash
  ssh-keyscan -p 22 -t rsa,ecdsa 호스트 2>/dev/null | grep -v '^#' | while read h t k; do echo "$t SHA256:$(echo "$k" | openssl base64 -d -A | openssl dgst -sha256 -binary | openssl base64)"; done
  ```
- 올릴 때는 `이름.part` 로 보낸 뒤 이름을 바꾸고, 받을 때도 끝까지 받은 뒤에만 파일이 생긴다. `list` 에 상대가 올리는 중인 파일이 보일 수 있으니 상대의 완료 규칙(완료 파일, 이름 변경)을 확인한다.
- 경로에 `*` `?` `\` 를 쓸 수 없다 (라이브러리가 여러 파일로 풀어 한꺼번에 지우는 것을 막음).
- 오류: `SftpFailure#isNotFound()`, `isTimeout()`.

## FTP · FTPS
SFTP 와 이름만 비슷한 다른 프로토콜이다. `nc 호스트 21` 의 첫 줄이 `220` 이면 FTP, `SSH-2.0` 이면 SFTP. 고를 수 있으면 SFTP 를 쓴다.
```properties
ftp.card.host=ftp.example.com
ftp.card.username=xiper
ftp.card.password=ENC(v1:...)
ftp.card.security=explicit
```
```java
FtpClient card = clients.get("card");                     // FtpClients 주입. 메서드는 SftpClient 와 같다 (execute 포함)
card.upload(Path.of("/data/a.csv"), "/in/a.csv");
```
| 설정 `ftp.{이름}.` | 기본 | |
|---|---|---|
| `host`, `username`, `password` | 필수 | |
| `security` | `explicit` | `explicit`: 접속 후 TLS 전환 · `implicit`: 처음부터 TLS · `none`: 일반 FTP |
| `port` | 21 (`implicit` 은 990) | |
| `encoding` | UTF-8 | 파일 이름 문자 집합. 한글이 깨지면 `MS949` 등 상대에 맞게 |
| `connect-timeout-seconds` · `read-timeout-seconds` | 10 · 60 | |

ID·비밀번호만으로 로그인한다고 일반 FTP 인 것은 아니다 (FTPS 도 같다). `security` 는 `curl -v --ssl-reqd --user ID ftp://호스트/` 로 확인해 고른다 (비밀번호는 실행 후 입력, TLS 가 안 되면 보내기 전에 멈춘다).

| 결과 | 설정 |
|---|---|
| 폴더 목록이 나옴 | `explicit` (기본값) |
| `curl: (64)` | TLS 미지원 → `none` |
| `curl: (60)` | TLS 는 지원, 인증서 확인 실패 → 상대 인증서를 JVM truststore 에 등록 (`none` 으로 바꾸지 않는다) |

- **`none` 은 비밀번호와 파일이 암호화되지 않는다.** VPN·전용선 안에서만 쓴다. 서버가 TLS 를 지원하지 않으면 `explicit` 은 비밀번호를 보내기 전에 실패하고, 평문으로 넘어가지 않는다.
- FTPS 는 인증서의 발급자와 호스트 이름을 확인한다. `host` 는 인증서에 적힌 이름으로.
- 수동(passive) 모드만 쓴다. 21번은 로그인·명령용이고 목록·전송은 서버가 정한 다른 포트로 한 번 더 접속한다. 로그인은 되는데 목록·전송이 시간 초과되면 상대 방화벽과 우리 쪽 나가는 방화벽에 수동 모드 포트 범위가 열려 있는지 확인한다.
- 데이터 연결의 TLS 세션 재사용을 강제하는 서버(vsftpd `require_ssl_reuse=YES` 등)와는 전송이 실패한다. 상대에 해제를 요청하거나 SFTP 를 쓴다.
- `.part` 규칙과 경로 제한은 SFTP 와 같다. 단, 전송 중 시간 초과면 접속을 끊으므로 상대 서버에 `.part` 가 남을 수 있다.
- MLSD 를 모르는 예전 서버는 LIST 로 읽는다. 이때 `modifiedAt` 은 서버 시간대를 몰라 어긋나거나 분 단위일 수 있고(없으면 `null`), 숨김 파일은 `exists` 가 못 찾을 수 있다.
- 오류: `FtpFailure#isNotFound()`, `isTimeout()`.

## 주의
- DB 트랜잭션 안에서 부르지 않는다. 상대가 느리면 그동안 DB 연결을 잡고 있고, 롤백해도 보낸 것은 되돌릴 수 없다.
- 화면 요청에서 오래 걸리는 연동은 `@BatchJob` 이나 `TaskProgressRegistry` 로.
- POST 가 시간 초과되면 상대가 처리했을 수도 있다. 다시 보내기 전에 조회로 확인한다.
- 사설 인증서를 쓰는 HTTPS·FTPS 는 JVM truststore 에 등록한다. 인증서 검사를 끄는 옵션은 없다.

## 구현 위치 · 테스트
`common/http/*`, `common/sftp/*`, `common/ftp/*`, `common/exception/ExternalException`
`HttpApiClientTest` 8, `SftpClientTest` 7, `FtpClientTest` 9 — 테스트 안에서 HTTP 서버(JDK)·SFTP 서버(Apache MINA SSHD)·FTP 서버(Apache FtpServer)를 띄운다. 실제 외부 시스템과는 연결해 보지 않았다.
