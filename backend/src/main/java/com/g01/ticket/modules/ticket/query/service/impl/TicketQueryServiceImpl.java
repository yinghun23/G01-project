package com.g01.ticket.modules.ticket.query.service.impl;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.g01.ticket.common.exception.BizException;
import com.g01.ticket.common.result.PageResult;
import com.g01.ticket.common.result.ResultCode;
import com.g01.ticket.modules.ticket.query.dto.TicketPageQueryDTO;
import com.g01.ticket.modules.ticket.query.mapper.TicketQueryMapper;
import com.g01.ticket.modules.ticket.query.service.TicketQueryService;
import com.g01.ticket.modules.ticket.query.util.PhoneMaskUtils;
import com.g01.ticket.modules.ticket.query.vo.RecordVO;
import com.g01.ticket.modules.ticket.query.vo.StatusLogVO;
import com.g01.ticket.modules.ticket.query.vo.TicketDetailVO;
import com.g01.ticket.modules.ticket.query.vo.TicketListItemVO;
import com.g01.ticket.security.LoginUser;
import com.g01.ticket.security.RoleCode;
import com.g01.ticket.security.UserContext;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TicketQueryServiceImpl implements TicketQueryService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final Set<String> TICKET_STATUSES = Set.of(
            "SUBMITTED", "AI_SUGGESTED", "ASSIGNED", "PROCESSING", "CLOSED");

    private final TicketQueryMapper ticketQueryMapper;

    @Override
    public PageResult<TicketListItemVO> list(TicketPageQueryDTO query) {
        LoginUser user = UserContext.getRequired();
        Long reporterId = null;
        Long assigneeId = null;
        RoleCode role = user.getRole();
        if (role == RoleCode.REPORTER) {
            reporterId = user.getUserId();
        } else if (role == RoleCode.ENGINEER) {
            assigneeId = user.getUserId();
        } else if (role != RoleCode.DISPATCHER) {
            throw new BizException(ResultCode.FORBIDDEN, "当前角色不可查看工单");
        }
        return pageQuery(query, reporterId, assigneeId);
    }

    @Override
    public PageResult<TicketListItemVO> mine(TicketPageQueryDTO query) {
        LoginUser user = UserContext.getRequired();
        if (user.getRole() == RoleCode.REPORTER) {
            return pageQuery(query, user.getUserId(), null);
        }
        if (user.getRole() == RoleCode.ENGINEER) {
            return pageQuery(query, null, user.getUserId());
        }
        throw new BizException(ResultCode.FORBIDDEN, "我的工单接口仅提交人和工程师可访问");
    }

    @Override
    public TicketDetailVO detail(Long id) {
        LoginUser user = UserContext.getRequired();
        TicketDetailVO detail = loadVisibleTicket(id, user);
        detail.setReporterPhone(PhoneMaskUtils.mask(detail.getReporterPhone()));
        detail.setAssigneePhone(PhoneMaskUtils.mask(detail.getAssigneePhone()));
        detail.setRecords(ticketQueryMapper.selectRecords(id));
        detail.setStatusLogs(ticketQueryMapper.selectStatusLogs(id));
        return detail;
    }

    @Override
    public List<StatusLogVO> statusLogs(Long id) {
        LoginUser user = UserContext.getRequired();
        loadVisibleTicket(id, user);
        return ticketQueryMapper.selectStatusLogs(id);
    }

    @Override
    public List<RecordVO> records(Long id) {
        LoginUser user = UserContext.getRequired();
        loadVisibleTicket(id, user);
        return ticketQueryMapper.selectRecords(id);
    }

    private PageResult<TicketListItemVO> pageQuery(TicketPageQueryDTO query,
                                                   Long reporterId, Long assigneeId) {
        if (query == null) {
            query = new TicketPageQueryDTO();
        }
        normalizeAndValidate(query);
        Page<TicketListItemVO> page = new Page<>(query.getPageNum(), query.getPageSize());
        IPage<TicketListItemVO> result = ticketQueryMapper.selectTicketPage(
                page, query, reporterId, assigneeId);
        return PageResult.of(result);
    }

    private void normalizeAndValidate(TicketPageQueryDTO query) {
        if (query.getPageNum() < 1) {
            throw new BizException(ResultCode.PARAM_ERROR, "pageNum 必须从 1 开始");
        }
        if (query.getPageSize() < 1) {
            throw new BizException(ResultCode.PARAM_ERROR, "pageSize 必须大于 0");
        }
        if (query.getPageSize() > MAX_PAGE_SIZE) {
            query.setPageSize(MAX_PAGE_SIZE);
        }
        if (query.getStartTime() != null && query.getEndTime() != null
                && query.getStartTime().isAfter(query.getEndTime())) {
            throw new BizException(ResultCode.PARAM_ERROR, "startTime 不得晚于 endTime");
        }
        if (query.getStatus() != null) {
            String status = query.getStatus().trim().toUpperCase(Locale.ROOT);
            query.setStatus(status.isEmpty() ? null : status);
            if (query.getStatus() != null && !TICKET_STATUSES.contains(query.getStatus())) {
                throw new BizException(ResultCode.PARAM_ERROR, "status 取值不合法");
            }
        }
        if (query.getKeyword() != null) {
            String keyword = query.getKeyword().trim();
            query.setKeyword(keyword.isEmpty() ? null : keyword);
        }
        if (query.getPriority() != null && (query.getPriority() < 1 || query.getPriority() > 3)) {
            throw new BizException(ResultCode.PARAM_ERROR, "priority 只能是 1、2、3");
        }
    }

    private TicketDetailVO loadVisibleTicket(Long id, LoginUser user) {
        if (id == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "工单 id 不能为空");
        }
        TicketDetailVO detail = ticketQueryMapper.selectDetail(id);
        if (detail == null) {
            throw new BizException(ResultCode.NOT_FOUND, "工单不存在");
        }
        if (!canView(detail, user)) {
            throw new BizException(ResultCode.FORBIDDEN, "无权查看该工单");
        }
        return detail;
    }

    private boolean canView(TicketDetailVO ticket, LoginUser user) {
        if (user.getRole() == RoleCode.DISPATCHER) {
            return true;
        }
        Long userId = user.getUserId();
        if (user.getRole() == RoleCode.REPORTER) {
            return userId != null && userId.equals(ticket.getReporterId());
        }
        if (user.getRole() == RoleCode.ENGINEER) {
            return userId != null && userId.equals(ticket.getAssigneeId());
        }
        return false;
    }
}
