package com.g01.ticket.modules.ticket.write.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.g01.ticket.common.exception.BizException;
import com.g01.ticket.common.result.ResultCode;
import com.g01.ticket.modules.master.entity.Engineer;
import com.g01.ticket.modules.master.mapper.EngineerMapper;
import com.g01.ticket.modules.ticket.entity.Ticket;
import com.g01.ticket.modules.ticket.write.core.TicketOperation;
import com.g01.ticket.modules.ticket.write.core.TicketRole;
import com.g01.ticket.modules.ticket.write.core.TicketStatus;
import com.g01.ticket.modules.ticket.write.core.TicketWriteStore;
import com.g01.ticket.modules.ticket.write.core.TicketRow;
import com.g01.ticket.modules.ticket.write.mapper.TicketLogMapper;
import com.g01.ticket.modules.ticket.write.mapper.TicketWriteMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * TicketWriteStore 的 MyBatis 实现。核心业务零依赖，本类只负责把数据落到真实 7 表 schema。
 * 与 C 共用同一个 Ticket 实体，仅读写各自需要的字段。
 */
@Component
@RequiredArgsConstructor
public class MyBatisTicketWriteStore implements TicketWriteStore {

    private final TicketWriteMapper ticketMapper;
    private final TicketLogMapper logMapper;
    private final EngineerMapper engineerMapper;

    @Override
    public TicketRow findById(Long ticketId) {
        return toRow(ticketMapper.selectById(ticketId));
    }

    @Override
    public TicketRow findByRequestId(String requestId) {
        return toRow(ticketMapper.findByRequestId(requestId));
    }

    @Override
    public Long insert(TicketRow row) {
        Ticket ticket = new Ticket();
        ticket.setTitle(row.getTitle());
        ticket.setDescription(row.getDescription());
        ticket.setLocation(row.getLocation());
        ticket.setCategoryId(row.getCategoryId());
        ticket.setPriority(row.getPriority() == null ? 2 : row.getPriority());
        ticket.setStatus(row.getStatus());
        ticket.setReporterId(row.getReporterId());
        ticket.setRequestId(row.getRequestId());
        ticket.setSubmitTime(row.getSubmitTime() != null ? row.getSubmitTime() : LocalDateTime.now());
        ticket.setVersion(0);
        ticket.setReworkCount(0);
        // ticket_no 用 requestId 前缀生成，保证非空且唯一（schema 要求 uk_ticket_no）
        ticket.setTicketNo("T" + System.currentTimeMillis()
                + Integer.toHexString(row.getRequestId().hashCode()).toUpperCase());
        try {
            ticketMapper.insert(ticket);
        } catch (DuplicateKeyException e) {
            throw new DuplicateRequestException("重复 requestId：" + row.getRequestId());
        }
        return ticket.getId();
    }

    @Override
    public int updateWithVersion(Long id, int expectedVersion, TicketRow patch) {
        Ticket entity = new Ticket();
        entity.setId(id);
        entity.setStatus(patch.getStatus());
        entity.setAssigneeId(patch.getAssigneeId());
        entity.setReworkCount(patch.getReworkCount());
        entity.setSubmitTime(patch.getSubmitTime());
        entity.setAssignTime(patch.getAssignTime());
        entity.setAcceptTime(patch.getAcceptTime());
        entity.setFinishTime(patch.getFinishTime());
        entity.setCloseTime(patch.getCloseTime());
        int rows = ticketMapper.updateWithVersion(entity, expectedVersion);
        if (rows == 0) {
            // 区分「工单不存在」与「版本冲突」
            if (ticketMapper.selectById(id) == null) {
                throw new BizException(ResultCode.NOT_FOUND, "工单不存在：" + id);
            }
        }
        return rows;
    }

    @Override
    public int clearAssignment(Long id, int expectedVersion) {
        return ticketMapper.clearAssignment(id, expectedVersion);
    }

    @Override
    public void adjustEngineerLoad(Long engineerUserId, int delta) {
        if (engineerUserId == null) {
            return;
        }
        engineerMapper.update(null, new LambdaUpdateWrapper<Engineer>()
                .eq(Engineer::getUserId, engineerUserId)
                .setSql("current_load = GREATEST(current_load + (" + delta + "), 0)"));
    }

    @Override
    public EngineerSlot findEngineerSlot(Long engineerUserId) {
        if (engineerUserId == null) {
            return null;
        }
        Engineer e = engineerMapper.selectOne(new LambdaQueryWrapper<Engineer>()
                .eq(Engineer::getUserId, engineerUserId));
        if (e == null) {
            return null;
        }
        return new EngineerSlot(e.getId(), e.getCapacity(), e.getCurrentLoad(), e.getOnDuty());
    }

    @Override
    public void insertStatusLog(Long ticketId, TicketStatus from, TicketStatus to,
                                TicketOperation operation, Long operatorId,
                                TicketRole role, String remark) {
        logMapper.insertStatusLog(ticketId,
                from == null ? null : from.getCode(),
                to == null ? null : to.getCode(),
                operatorId, role == null ? "SYSTEM" : role.getCode(), remark);
    }

    @Override
    public void insertRecord(Long ticketId, TicketOperation operation, Long operatorId, String content) {
        logMapper.insertRecord(ticketId, operation.getCode(), operatorId, content);
    }

    @Override
    public void writeLog(Long ticketId, String action, Long operatorId, String role, String remark) {
        logMapper.insertRecord(ticketId, action, operatorId, remark);
    }

    @Override
    public List<TicketOperation> listOperations(Long ticketId) {
        return List.of();
    }

    private static TicketRow toRow(Ticket t) {
        if (t == null) {
            return null;
        }
        TicketRow row = new TicketRow();
        row.setId(t.getId());
        row.setTicketNo(t.getTicketNo());
        row.setTitle(t.getTitle());
        row.setDescription(t.getDescription());
        row.setLocation(t.getLocation());
        row.setCategoryId(t.getCategoryId());
        row.setPriority(t.getPriority());
        row.setReporterId(t.getReporterId());
        row.setAssigneeId(t.getAssigneeId());
        row.setStatus(t.getStatus());
        row.setReworkCount(t.getReworkCount());
        row.setRequestId(t.getRequestId());
        row.setVersion(t.getVersion() == null ? 0 : t.getVersion());
        row.setSubmitTime(t.getSubmitTime());
        row.setAssignTime(t.getAssignTime());
        row.setAcceptTime(t.getAcceptTime());
        row.setFinishTime(t.getFinishTime());
        row.setCloseTime(t.getCloseTime());
        return row;
    }
}
