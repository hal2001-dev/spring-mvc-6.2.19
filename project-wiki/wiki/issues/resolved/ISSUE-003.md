# ISSUE-003: 서버 IP 가 가상 인터페이스 주소로 기록

**상태**: resolved · **등록/해결**: 2026-12-22

## 증상
batch_execution.server_ip = `192.168.158.0`. 실제 IP 는 `192.168.0.71`(en1).
## 원인 분석
`NetworkInterface` 순회에서 첫 사설 IPv4 를 고름 → Docker/OrbStack `bridge107` 이 먼저 나옴. `isVirtual()` 은 서브 인터페이스만 판별.
## 해결 방법
1) `server.ip` 설정 2) UDP connect(패킷 전송 없음)로 기본 경로 출발지 IP 3) bridge·docker·veth·utun 등 이름 제외 후 순회.
## 재발 방지
여러 NIC 서버는 `server.ip` 를 명시. 검증: 재기동 후 `192.168.0.71`.
