package com.example.board.common;

import java.io.IOException;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.util.Collections;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 현재 서버(인스턴스) 정보: 배치 실행 기록·접속 로그에 쓴다. 기동 시 한 번만 조회한다.
 * 이름은 server.name 설정값, 없으면 호스트명.
 */
@Component
public class ServerInfo {

    private final String name;
    private final String ip;
    private final long processId;

    public ServerInfo(Environment env) {
        String configured = env.getProperty("server.name");
        this.name = StringUtils.hasText(configured) ? configured.trim() : hostName();
        String configuredIp = env.getProperty("server.ip");
        this.ip = StringUtils.hasText(configuredIp) ? configuredIp.trim() : detectIp();
        this.processId = ProcessHandle.current().pid();
    }

    public String name() { return name; }
    public String ip() { return ip; }
    public long processId() { return processId; }

    private static String hostName() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException e) {
            return "unknown";
        }
    }

    /**
     * 서버 IP 추정 순서:
     * 1) 기본 경로(default route)로 나가는 출발지 IP — UDP connect 는 패킷을 보내지 않고 경로만 정한다
     * 2) 가상 인터페이스(bridge·docker·veth·utun 등)를 뺀 첫 사설 IPv4
     * 정확한 값이 필요하면 server.ip 로 지정한다.
     */
    private static String detectIp() {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.connect(InetAddress.getByName("192.0.2.1"), 9); // TEST-NET-1 (RFC 5737), 실제 전송 없음
            InetAddress local = socket.getLocalAddress();
            if (local != null && !local.isAnyLocalAddress() && !local.isLoopbackAddress()) {
                return local.getHostAddress();
            }
        } catch (IOException | RuntimeException ignored) {
            // 네트워크가 없으면 인터페이스 검색으로
        }
        return siteLocalIp();
    }

    private static String siteLocalIp() {
        try {
            for (NetworkInterface nic : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!nic.isUp() || nic.isLoopback() || nic.isVirtual() || isVirtualName(nic.getName())) {
                    continue;
                }
                for (InetAddress addr : Collections.list(nic.getInetAddresses())) {
                    if (addr.isSiteLocalAddress() && addr.getAddress().length == 4) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (SocketException ignored) {
            // IP 를 못 구해도 서비스에는 영향 없음
        }
        return null;
    }

    private static boolean isVirtualName(String name) {
        return name.matches("^(bridge|docker|br-|veth|virbr|vmnet|vboxnet|utun|tun|tap|awdl|llw).*");
    }
}
