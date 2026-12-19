package com.g01.ticket.modules.export.controller;

import com.g01.ticket.modules.export.dto.TicketExportQueryDTO;
import com.g01.ticket.modules.export.service.ExportService;
import com.g01.ticket.modules.stats.dto.StatsRangeQueryDTO;
import com.g01.ticket.security.RequireRole;
import com.g01.ticket.security.RoleCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

/** 报表导出，整组接口仅调度员可访问。 */
@Tag(name = "08-报表导出")
@Validated
@RestController
@RequestMapping("/api/exports")
@RequireRole(RoleCode.DISPATCHER)
@RequiredArgsConstructor
public class ExportController {

    private final ExportService exportService;

    @Operation(summary = "导出工单明细 CSV", description = "UTF-8 BOM，Excel 可直接打开；支持与列表一致的筛选，单次最多 5000 条")
    @GetMapping(value = "/tickets", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<byte[]> tickets(@Valid @ParameterObject TicketExportQueryDTO query) {
        return csv(exportService.tickets(query), "工单明细报表_" + LocalDate.now());
    }

    @Operation(summary = "导出统计报表 CSV", description = "概览、AI 建议采纳率、平均处理时长三段汇总")
    @GetMapping(value = "/stats", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<byte[]> stats(@ParameterObject StatsRangeQueryDTO range) {
        return csv(exportService.stats(range), "统计看板报表_" + LocalDate.now());
    }

    private ResponseEntity<byte[]> csv(byte[] body, String filename) {
        String encoded = URLEncoder.encode(filename + ".csv", StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .contentLength(body.length)
                .body(body);
    }
}
