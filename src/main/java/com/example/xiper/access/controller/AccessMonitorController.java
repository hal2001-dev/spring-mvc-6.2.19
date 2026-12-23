package com.example.xiper.access.controller;

import com.example.xiper.access.domain.AccessLogSearch;
import com.example.xiper.access.service.AccessMonitorService;
import com.example.xiper.common.service.ServiceId;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;

/** 사용자 접속 모니터링: GET /actions/access-monitor */
@Controller
@ServiceId("access-monitor")
public class AccessMonitorController {

    private final AccessMonitorService monitorService;

    public AccessMonitorController(AccessMonitorService monitorService) {
        this.monitorService = monitorService;
    }

    @GetMapping("/actions/access-monitor")
    public String access(@ModelAttribute("search") AccessLogSearch search,
                         @RequestParam(defaultValue = "1") int hours,
                         Model model) {
        int range = Math.min(Math.max(hours, 1), 24 * 30);
        model.addAttribute("hours", range);
        model.addAttribute("overview", monitorService.overview(range));
        model.addAttribute("endpoints", monitorService.slowEndpoints(range));
        model.addAttribute("sessions", monitorService.sessions(range));
        model.addAttribute("result", monitorService.search(search));
        model.addAttribute("dropped", monitorService.droppedCount());
        return "monitor/access";
    }
}
