package com.example.xiper.login.controller;

import com.example.xiper.common.RequestContext;
import com.example.xiper.common.interceptor.ControlInterceptor;
import com.example.xiper.common.web.Flash;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 데모용 로그인: 비밀번호 없이 사용자 ID 만 세션에 저장한다 (접속 로그의 사용자 ID 확인용).
 * 실제 서비스에서는 Spring Security 등으로 교체하고, 접속 로그는 같은 세션 키(또는 Principal)를 읽으면 된다.
 */
@Controller
public class LoginController {

    @GetMapping("/login")
    public String loginForm(@RequestParam(required = false) String redirect, Model model) {
        model.addAttribute("redirect", ControlInterceptor.safeRedirect(redirect));
        return "login";
    }

    @PostMapping("/login")
    public String login(@RequestParam String userId,
                        @RequestParam(name = "redirect", required = false) String target,
                        HttpServletRequest request, RedirectAttributes redirect) {
        String id = userId.trim();
        String next = ControlInterceptor.safeRedirect(target);
        if (!StringUtils.hasText(id) || id.length() > 50 || !id.matches("[\\w.@-]+")) {
            Flash.message(redirect, "login.invalidId");
            redirect.addAttribute("redirect", next);
            return "redirect:/login";
        }
        // 세션 고정 공격 방지: 로그인 시 세션 ID 교체
        request.getSession(true);
        request.changeSessionId();
        request.getSession().setAttribute(RequestContext.LOGIN_USER, id);
        Flash.message(redirect, "login.welcome", id);
        return "redirect:" + next;
    }

    @PostMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login";
    }
}
