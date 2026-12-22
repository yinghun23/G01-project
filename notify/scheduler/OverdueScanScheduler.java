package com.g01.ticket.modules.notify.scheduler;

import com.g01.ticket.modules.notify.mapper.SysNotificationMapper;
import com.g01.ticket.modules.notify.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * SLA 超时预警：按工单分类的 sla_hours 扫描超时未关闭工单，
 * 通知调度员与当前处理工程师；同一工单 24 小时内只预警一次。
 * 测试用的 h2 profile 不启用，避免定时任务干扰集成测试。
 */
@Slf4j
@Component
@Profile("!h2")
@RequiredArgsConstructor
public class OverdueScanScheduler {

    private final SysNotificationMapper notificationMapper;
    private final NotificationService notificationService;

    @Scheduled(fixedDelay = 60000, initialDelay = 20000)
    public void scan() {
        try {
            List<Map<String, Object>> overdue = notificationMapper.findOverdueTickets();
            for (Map<String, Object> row : overdue) {
                Long ticketId = longVal(row.get("ticketId"));
                if (ticketId == null || notificationMapper.countRecentOverdue(ticketId) > 0) continue;
                String title = "工单超时预警";
                String content = "工单「" + row.get("title") + "」已超过分类 SLA（"
                        + row.get("slaHours") + " 小时）仍未关闭，请尽快处理";
                notificationService.notifyDispatchers("OVERDUE", title, content, ticketId);
                Long assigneeId = longVal(row.get("assigneeId"));
                if (assigneeId != null) {
                    notificationService.notifyUser(assigneeId, "OVERDUE", title, content, ticketId);
                }
            }
            if (!overdue.isEmpty()) {
                log.info("SLA 超时扫描完成，超时工单 {} 张", overdue.size());
            }
        } catch (Exception e) {
            log.warn("SLA 超时扫描失败：{}", e.getMessage());
        }
    }

    private static Long longVal(Object v) {
        return v instanceof Number n ? n.longValue() : null;
    }
}
