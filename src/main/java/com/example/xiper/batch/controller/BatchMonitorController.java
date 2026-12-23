package com.example.xiper.batch.controller;

import com.example.xiper.batch.domain.BatchStatus;
import com.example.xiper.batch.service.BatchMonitorService;
import com.example.xiper.common.service.ServiceId;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** 배치 모니터링 화면: GET /batch?job=&status=&page= */
@Controller
@ServiceId("batch-monitor")
@RequestMapping("/actions/batch-monitor")
public class BatchMonitorController {

    private final BatchMonitorService monitorService;

    public BatchMonitorController(BatchMonitorService monitorService) {
        this.monitorService = monitorService;
    }

    @GetMapping
    public String monitor(@RequestParam(defaultValue = "") String job,
                          @RequestParam(required = false) BatchStatus status,
                          @RequestParam(defaultValue = "1") int page,
                          Model model) {
        model.addAttribute("summaries", monitorService.summaries());
        model.addAttribute("jobNames", monitorService.jobNames());
        model.addAttribute("statuses", BatchStatus.values());
        model.addAttribute("result", monitorService.search(job, status, page));
        model.addAttribute("job", job);
        model.addAttribute("status", status);
        return "batch/monitor";
    }
}
