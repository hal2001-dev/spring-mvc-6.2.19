package com.example.xiper.common.security;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** API 클라이언트(curl·테스트 도구)용 토큰 발급. 화면은 meta 태그를 쓰므로 필요 없다. */
@RestController
public class CsrfController {

    @GetMapping("/api/csrf")
    public Map<String, String> token(HttpServletRequest request) {
        return Map.of("header", CsrfToken.HEADER, "parameter", CsrfToken.PARAMETER, "token", CsrfToken.get(request));
    }
}
