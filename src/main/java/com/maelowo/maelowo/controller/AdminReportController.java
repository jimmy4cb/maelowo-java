package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.service.ReportsService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/admin/reports")
public class AdminReportController {

    private final ReportsService reportsService;

    public AdminReportController(ReportsService reportsService) {
        this.reportsService = reportsService;
    }

    @GetMapping
    public String reports(Model model) {
        model.addAttribute("report", reportsService.buildSnapshot());
        return "admin/reports/index";
    }
}
