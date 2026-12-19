package com.g01.ticket.modules.export.service;

import com.g01.ticket.modules.export.dto.TicketExportQueryDTO;
import com.g01.ticket.modules.export.mapper.ExportMapper;
import com.g01.ticket.modules.stats.dto.StatsRangeQueryDTO;
import com.g01.ticket.modules.stats.service.StatsService;
import com.g01.ticket.modules.stats.vo.AdoptionStatVO;
import com.g01.ticket.modules.stats.vo.DurationStatVO;
import com.g01.ticket.modules.stats.vo.StatsOverviewVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 报表导出：生成 UTF-8 BOM 的 CSV，Excel 双击即可正确显示中文。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExportService {

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String[] TICKET_HEADERS = {
            "工单号", "标题", "分类", "优先级", "状态", "位置", "提交人", "处理人", "处理班组",
            "AI置信度", "AI建议是否采纳", "验收评分", "返工次数", "SLA时限(小时)", "是否超时",
            "提交时间", "派单时间", "完工时间", "关闭时间"
    };
    private static final String[] TICKET_COLUMNS = {
            "ticket_no", "title", "category_name", "priority", "status", "location",
            "reporter_name", "assignee_name", "engineer_group",
            "suggestion_confidence", "suggestion_adopted", "score", "rework_count", "sla_hours", "overdue",
            "submit_time", "assign_time", "finish_time", "close_time"
    };

    private final ExportMapper exportMapper;
    private final StatsService statsService;

    public byte[] tickets(TicketExportQueryDTO query) {
        List<LinkedHashMap<String, Object>> rows = exportMapper.selectTickets(query);
        CsvWriter csv = new CsvWriter();
        csv.row((Object[]) TICKET_HEADERS);
        for (Map<String, Object> row : rows) {
            Object[] cells = new Object[TICKET_COLUMNS.length];
            for (int i = 0; i < TICKET_COLUMNS.length; i++) {
                cells[i] = display(TICKET_COLUMNS[i], row.get(TICKET_COLUMNS[i]));
            }
            csv.row(cells);
        }
        log.info("导出工单报表 rows={}", rows.size());
        return csv.bytes();
    }

    public byte[] stats(StatsRangeQueryDTO range) {
        StatsOverviewVO overview = statsService.getOverview();
        AdoptionStatVO adoption = statsService.getAdoption(range == null ? new StatsRangeQueryDTO() : range);
        DurationStatVO duration = statsService.getDuration();
        CsvWriter csv = new CsvWriter();
        csv.row("报表生成时间", LocalDateTime.now().format(DT));
        csv.blank();
        csv.row("【一、概览】");
        csv.row("指标", "数值");
        csv.row("工单总数", overview.getTotalTickets());
        csv.row("今日新增", overview.getTodayNew());
        csv.row("超时未关闭", overview.getOverdueCount());
        if (overview.getStatusCounts() != null) {
            overview.getStatusCounts().forEach((k, v) -> csv.row("状态 " + k + "（" + statusLabel(k) + "）", v));
        }
        csv.blank();
        csv.row("【二、AI 建议采纳率】");
        csv.row("建议总数", adoption.getTotalCount());
        csv.row("采纳数", adoption.getAdoptedCount());
        csv.row("采纳率", pct(adoption.getAdoptionRate()));
        csv.row("驳回数", adoption.getRejectedCount());
        csv.row("驳回率", pct(adoption.getRejectionRate()));
        csv.row("分类", "建议总数", "采纳数", "采纳率", "驳回数", "驳回率");
        if (adoption.getGroups() != null) {
            adoption.getGroups().forEach(g -> csv.row(g.getCategoryName(), g.getTotalCount(), g.getAdoptedCount(),
                    pct(g.getAdoptionRate()), g.getRejectedCount(), pct(g.getRejectionRate())));
        }
        csv.blank();
        csv.row("【三、平均处理时长】");
        csv.row("已关闭工单数", duration.getClosedCount());
        csv.row("平均处理分钟", duration.getAvgMinutes());
        csv.row("分类", "已关闭工单数", "平均处理分钟");
        if (duration.getGroups() != null) {
            duration.getGroups().forEach(g -> csv.row(g.getCategoryName(), g.getClosedCount(), g.getAvgMinutes()));
        }
        log.info("导出统计报表完成");
        return csv.bytes();
    }

    private Object display(String column, Object value) {
        if (value == null) return "";
        return switch (column) {
            case "status" -> statusLabel(String.valueOf(value));
            case "priority" -> switch (String.valueOf(value)) {
                case "1" -> "低";
                case "2" -> "中";
                case "3" -> "高";
                default -> value;
            };
            case "suggestion_adopted" -> switch (String.valueOf(value)) {
                case "1", "true" -> "已采纳";
                case "0", "false" -> "未采纳/驳回";
                default -> value;
            };
            case "overdue" -> "1".equals(String.valueOf(value)) ? "是" : "否";
            default -> value instanceof LocalDateTime dt ? dt.format(DT) : value;
        };
    }

    private String statusLabel(String code) {
        if (code == null) return "";
        return switch (code) {
            case "SUBMITTED" -> "待分派";
            case "AI_SUGGESTED" -> "AI 已建议";
            case "ASSIGNED" -> "已派单";
            case "PROCESSING" -> "处理中";
            case "CLOSED" -> "已关闭";
            default -> code;
        };
    }

    private String pct(BigDecimal v) {
        if (v == null) return "";
        return v.multiply(new BigDecimal("100")).setScale(2, java.math.RoundingMode.HALF_UP) + "%";
    }

    /** 极简 CSV 写入：转义引号/逗号/换行，并对公式前缀做防注入处理。 */
    static final class CsvWriter {
        private final StringBuilder sb = new StringBuilder("\uFEFF");

        CsvWriter row(Object... cells) {
            for (int i = 0; i < cells.length; i++) {
                if (i > 0) sb.append(',');
                sb.append(escape(cells[i] == null ? "" : String.valueOf(cells[i])));
            }
            sb.append("\r\n");
            return this;
        }

        CsvWriter blank() {
            sb.append("\r\n");
            return this;
        }

        byte[] bytes() {
            return sb.toString().getBytes(StandardCharsets.UTF_8);
        }

        private String escape(String raw) {
            String v = raw;
            if (v.startsWith("=") || v.startsWith("+") || v.startsWith("-") || v.startsWith("@")) {
                v = "'" + v;
            }
            if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
                return "\"" + v.replace("\"", "\"\"") + "\"";
            }
            return v;
        }
    }
}
