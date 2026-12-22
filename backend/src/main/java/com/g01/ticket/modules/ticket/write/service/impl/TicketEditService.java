package com.g01.ticket.modules.ticket.write.service.impl;

import com.g01.ticket.common.exception.BizException;
import com.g01.ticket.common.result.ResultCode;
import com.g01.ticket.modules.master.entity.TicketCategory;
import com.g01.ticket.modules.master.mapper.TicketCategoryMapper;
import com.g01.ticket.modules.ticket.entity.Ticket;
import com.g01.ticket.modules.ticket.write.dto.EditTicketDTO;
import com.g01.ticket.modules.ticket.write.mapper.TicketLogMapper;
import com.g01.ticket.modules.ticket.write.mapper.TicketWriteMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 调度员编辑工单基础信息。不是状态流转，因此不进入 TicketStateMachine；
 * 但仍然使用版本号 CAS，并在 ticket_record 留下前后值，便于「操作留痕」完整可追溯。
 */
@Service
@RequiredArgsConstructor
public class TicketEditService {

    private final TicketWriteMapper ticketMapper;
    private final TicketLogMapper logMapper;
    private final TicketCategoryMapper categoryMapper;

    @Transactional(rollbackFor = Exception.class)
    public void editBasicInfo(Long ticketId, EditTicketDTO dto, Long operatorId) {
        Ticket current = ticketMapper.selectById(ticketId);
        if (current == null) {
            throw new BizException(ResultCode.NOT_FOUND, "工单不存在：" + ticketId);
        }
        if (operatorId == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        if (dto.getVersion() != null && !Objects.equals(dto.getVersion(), current.getVersion())) {
            throw conflict();
        }

        TicketCategory category = categoryMapper.selectById(dto.getCategoryId());
        if (category == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "工单分类不存在：" + dto.getCategoryId());
        }

        String title = dto.getTitle().trim();
        String description = dto.getDescription().trim();
        String location = dto.getLocation().trim();
        Integer priority = dto.getPriority();

        List<String> changes = new ArrayList<>();
        if (!Objects.equals(title, current.getTitle())) {
            changes.add("标题「" + cut(current.getTitle(), 20) + "」→「" + cut(title, 20) + "」");
        }
        if (!Objects.equals(description, current.getDescription())) {
            changes.add("问题描述已修改");
        }
        if (!Objects.equals(location, current.getLocation())) {
            changes.add("地点「" + cut(current.getLocation(), 20) + "」→「" + cut(location, 20) + "」");
        }
        if (!Objects.equals(category.getId(), current.getCategoryId())) {
            TicketCategory oldCategory = categoryMapper.selectById(current.getCategoryId());
            String oldName = oldCategory == null ? String.valueOf(current.getCategoryId()) : oldCategory.getName();
            changes.add("分类「" + cut(oldName, 20) + "」→「" + cut(category.getName(), 20) + "」");
        }
        if (!Objects.equals(priority, current.getPriority())) {
            changes.add("优先级 " + priorityLabel(current.getPriority()) + " → " + priorityLabel(priority));
        }
        if (changes.isEmpty()) {
            return;
        }

        int expectedVersion = dto.getVersion() == null ? current.getVersion() : dto.getVersion();
        int rows = ticketMapper.updateBasicInfoWithVersion(ticketId, title, description, location,
                category.getId(), priority, expectedVersion);
        if (rows == 0) {
            throw conflict();
        }
        String summary = cut("修改工单信息：" + String.join("；", changes), 500);
        logMapper.insertRecord(ticketId, "EDIT_TICKET", operatorId, summary);
    }

    private static BizException conflict() {
        return new BizException(1000, "乐观锁冲突：工单已被他人修改，请刷新后重试");
    }

    private static String priorityLabel(Integer priority) {
        if (priority == null) return "未设置";
        switch (priority) {
            case 1: return "低";
            case 2: return "中";
            case 3: return "高";
            default: return String.valueOf(priority);
        }
    }

    private static String cut(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max) + "…";
    }
}
