package com.contract.riskcontrol.controller;

import com.contract.riskcontrol.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Tag(name = "报表导出", description = "发票、合同、报销与风控审查记录 CSV 导出")
@RestController
@RequestMapping("/api/reports")
@PreAuthorize("hasAnyRole('ADMIN', 'FINANCE', 'LEGAL')")
public class ReportController {

    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @Operation(summary = "导出报表 CSV", description = "type 可选 invoices/contracts/reimbursements/risk；status 为对应状态筛选")
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(
            @Parameter(description = "报表类型: invoices/contracts/reimbursements/risk") @RequestParam String type,
            @Parameter(description = "状态筛选（可选）") @RequestParam(required = false) String status) {

        byte[] content = reportService.exportCsv(type, status);
        String safeType = type == null ? "report" : type.replaceAll("[^a-zA-Z0-9_-]", "");
        String filename = "report_" + safeType + "_" + LocalDateTime.now().format(FILE_TIME) + ".csv";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("text", "csv", StandardCharsets.UTF_8));
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"");
        headers.setContentLength(content.length);
        return new ResponseEntity<>(content, headers, HttpStatus.OK);
    }
}
