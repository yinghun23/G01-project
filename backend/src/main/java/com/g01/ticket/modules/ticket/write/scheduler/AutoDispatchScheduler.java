package com.g01.ticket.modules.ticket.write.scheduler;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.g01.ticket.modules.ai.dto.EngineerCandidateScore;
import com.g01.ticket.modules.ai.engine.CandidateScorer;
import com.g01.ticket.modules.auth.entity.SysUser;
import com.g01.ticket.modules.auth.mapper.SysUserMapper;
import com.g01.ticket.modules.master.entity.Engineer;
import com.g01.ticket.modules.master.entity.TicketCategory;
import com.g01.ticket.modules.master.mapper.EngineerMapper;
import com.g01.ticket.modules.master.mapper.TicketCategoryMapper;
import com.g01.ticket.modules.ticket.entity.Ticket;
import com.g01.ticket.modules.ticket.write.core.TicketStatus;
import com.g01.ticket.modules.ticket.write.mapper.TicketWriteMapper;
import com.g01.ticket.modules.ticket.write.service.TicketWriteFacade;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 接单超时自动改派。
 * <p>工单处于 ASSIGNED 且超过指定时间仍未接单时，按分类技能匹配、在岗且负载未满
 * 的工程师重新派单；候选排序复用 AI 建议引擎的 CandidateScorer，当前未接单的
 * 工程师会被排除。回收和重新派单在同一事务中完成。</p>
 * <p>只处理本次应用启动之后进入待接单状态的工单，避免启动时把演示/历史数据批量改派。</p>
 */
@Slf4j
@Component
@Profile("!h2")
@RequiredArgsConstructor
public class AutoDispatchScheduler {

    private final TicketWriteMapper ticketMapper;
    private final TicketCategoryMapper categoryMapper;
    private final EngineerMapper engineerMapper;
    private final SysUserMapper userMapper;
    private final CandidateScorer candidateScorer;
    private final TicketWriteFacade writeFacade;

    /** 应用启动时间：只自动改派启动后被派单且仍未接单的工单。 */
    private final LocalDateTime startedAt = LocalDateTime.now();

    @Value("${g01.auto-dispatch.accept-timeout-minutes:10}")
    private long acceptTimeoutMinutes;

    @Scheduled(
            fixedDelayString = "${g01.auto-dispatch.scan-interval-ms:30000}",
            initialDelayString = "${g01.auto-dispatch.initial-delay-ms:30000}")
    public void scan() {
        if (acceptTimeoutMinutes <= 0) {
            return;
        }
        try {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime cutoff = now.minusMinutes(acceptTimeoutMinutes);
            List<Ticket> overdue = ticketMapper.selectList(Wrappers.<Ticket>lambdaQuery()
                    .eq(Ticket::getStatus, TicketStatus.ASSIGNED.getCode())
                    .isNotNull(Ticket::getAssignTime)
                    .le(Ticket::getAssignTime, cutoff)
                    .ge(Ticket::getAssignTime, startedAt)
                    .orderByAsc(Ticket::getAssignTime));
            if (overdue.isEmpty()) {
                return;
            }
            Long dispatcherId = findDispatcherId();
            if (dispatcherId == null) {
                log.warn("自动改派跳过：没有启用中的调度员账号作为操作人");
                return;
            }
            for (Ticket ticket : overdue) {
                reassign(ticket, dispatcherId);
            }
        } catch (Exception e) {
            log.warn("接单超时自动改派扫描失败：{}", e.getMessage());
        }
    }

    private void reassign(Ticket ticket, Long dispatcherId) {
        if (ticket.getAssigneeId() == null) {
            return;
        }
        TicketCategory category = categoryMapper.selectById(ticket.getCategoryId());
        if (category == null || category.getCode() == null || category.getCode().isBlank()) {
            log.debug("自动改派跳过：工单 {} 缺少分类信息", ticket.getId());
            return;
        }
        // CandidateScorer 负责过滤在岗、负载未满且技能匹配的工程师，并按既有规则排序
        List<Engineer> engineers = engineerMapper.selectList(Wrappers.<Engineer>lambdaQuery()
                .eq(Engineer::getOnDuty, 1));
        EngineerCandidateScore target = candidateScorer
                .score(category.getCode(), engineers, Map.of())
                .stream()
                .filter(c -> c.getUserId() != null
                        && !Objects.equals(c.getUserId(), ticket.getAssigneeId()))
                .findFirst()
                .orElse(null);
        if (target == null) {
            log.debug("自动改派跳过：工单 {} 没有可用的空闲工程师", ticket.getId());
            return;
        }
        try {
            writeFacade.autoReassign(ticket.getId(), target.getUserId(), dispatcherId);
            log.info("自动改派成功：工单 {}（{}），原处理人 userId={} → {}（userId={}），当前负载 {}/{}",
                    ticket.getId(), ticket.getTitle(), ticket.getAssigneeId(),
                    target.getName(), target.getUserId(), target.getCurrentLoad(), target.getCapacity());
        } catch (Exception e) {
            log.warn("自动改派失败：工单 {}，原因={}", ticket.getId(), e.getMessage());
        }
    }

    private Long findDispatcherId() {
        SysUser dispatcher = userMapper.selectOne(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getRoleCode, "DISPATCHER")
                .eq(SysUser::getStatus, 1)
                .orderByAsc(SysUser::getId)
                .last("LIMIT 1"));
        return dispatcher == null ? null : dispatcher.getId();
    }
}
