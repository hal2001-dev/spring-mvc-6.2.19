package com.example.board.web.admin;

import com.example.board.admin.SystemInfoService;
import com.example.board.common.service.ServiceAuthorizer;
import com.example.board.common.service.ServiceId;
import com.example.board.web.service.ServiceRegistry;
import java.util.List;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/** 시스템 정보 (서버 환경·설정·메시지·공통코드·서비스·그리드·SQL). 읽기 전용, 관리자만 (AdminInterceptor). */
@Controller
@ServiceId("system-info")
@RequestMapping("/actions/system-info")
public class SystemInfoController {

    /** 서비스 탭 한 줄. */
    public record ServiceRow(String id, String name, List<String> patterns, String controllers) {
    }

    private final SystemInfoService service;
    private final ServiceRegistry serviceRegistry;
    private final ServiceAuthorizer authorizer;
    private final MessageSource messageSource;

    public SystemInfoController(SystemInfoService service, ServiceRegistry serviceRegistry,
                                ServiceAuthorizer authorizer, MessageSource messageSource) {
        this.service = service;
        this.serviceRegistry = serviceRegistry;
        this.authorizer = authorizer;
        this.messageSource = messageSource;
    }

    @GetMapping
    public String view(Model model) {
        model.addAttribute("server", service.server());
        model.addAttribute("config", service.config());
        model.addAttribute("messages", service.messages());
        model.addAttribute("codes", service.codes());
        model.addAttribute("grids", service.grids());
        model.addAttribute("sqls", service.sqls());
        model.addAttribute("services", serviceRegistry.all().stream()
                .map(s -> new ServiceRow(s.id(),
                        messageSource.getMessage("service." + s.id(), null, "(service." + s.id() + " 없음)",
                                LocaleContextHolder.getLocale()),
                        s.patterns(), String.join(", ", s.controllers())))
                .toList());
        model.addAttribute("sharedPatterns", serviceRegistry.sharedPatterns());
        model.addAttribute("authorizer", AopUtils.getTargetClass(authorizer).getName());
        return "admin/system";
    }
}
