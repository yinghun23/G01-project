package com.g01.ticket.modules.notify.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.g01.ticket.modules.auth.entity.SysUser;
import com.g01.ticket.modules.auth.mapper.SysUserMapper;
import com.g01.ticket.modules.notify.entity.SysNotification;
import com.g01.ticket.modules.notify.mapper.SysNotificationMapper;
import com.g01.ticket.modules.notify.service.NotificationService;
import com.g01.ticket.modules.ticket.write.core.TicketCommand;
import com.g01.ticket.modules.ticket.write.core.TicketOperation;
import com.g01.ticket.modules.ticket.write.core.TicketRow;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final SysNotificationMapper notificationMapper;
    private final SysUserMapper userMapper;

    @Override
    public void notifyUser(Long userId, String type, String title, String content, Long ticketId) {
        if (userId == null) return;
        SysNotification n = new SysNotification();
        n.setUserId(userId);
        n.setType(type);
        n.setTitle(cut(title, 100));
        n.setContent(cut(content, 500));
        n.setTicketId(ticketId);
        n.setIsRead(0);
        notificationMapper.insert(n);
    }

    @Override
    public void notifyDispatchers(String type, String title, String content, Long ticketId) {
        userMapper.selectList(Wrappers.<SysUser>lambdaQuery()
                        .eq(SysUser::getRoleCode, "DISPATCHER")
                        .eq(SysUser::getStatus, 1))
                .forEach(u -> notifyUser(u.getId(), type, title, content, ticketId));
    }

    @Override
    public void onTicketWritten(TicketCommand cmd, TicketRow before, TicketRow after) {
        TicketOperation op = cmd.getOperation();
        Long ticketId = cmd.getTicketId();
        if (ticketId == null) ticketId = after == null ? null : after.getId();
        String title = after != null && after.getTitle() != null ? after.getTitle() : "工单";
        switch (op) {
            case ASSIGN, ADOPT -> notifyUser(cmd.getTargetId(), "TASK_ASSIGNED",
                    "新任务已派给你", title + " 已派给你，请及时接单处理", ticketId);
            case SUBMIT_RESULT -> notifyUser(after == null ? null : after.getReporterId(), "RESULT_READY",
                    "工单已完工，待验收", title + " 工程师已提交处理结果，请验收", ticketId);
            case ACCEPTANCE_PASS -> notifyUser(after == null ? null : after.getAssigneeId(), "ACCEPTED",
                    "工单验收通过", title + " 已由提交人验收通过", ticketId);
            case ACCEPTANCE_REJECT -> notifyUser(after == null ? null : after.getAssigneeId(), "REWORK",
                    "工单需返工", title + " 验收不通过：" + cmd.getReason(), ticketId);
            case RECALL -> notifyUser(before == null ? null : before.getAssigneeId(), "RECALL",
                    "工单已被回收", title + " 已被调度员回收，原因：" + cmd.getReason(), ticketId);
            case FORCE_CLOSE -> {
                notifyUser(after == null ? null : after.getReporterId(), "CLOSED",
                        "工单被强制关闭", title + " 已被调度员强制关闭", ticketId);
                notifyUser(after == null ? null : after.getAssigneeId(), "CLOSED",
                        "工单被强制关闭", title + " 已被调度员强制关闭", ticketId);
            }
            default -> { }
        }
    }

    @Override
    public List<SysNotification> mine(Long userId) {
        return notificationMapper.selectList(Wrappers.<SysNotification>lambdaQuery()
                .eq(SysNotification::getUserId, userId)
                .orderByDesc(SysNotification::getCreateTime)
                .last("LIMIT 50"));
    }

    @Override
    public long unreadCount(Long userId) {
        Long n = notificationMapper.selectCount(Wrappers.<SysNotification>lambdaQuery()
                .eq(SysNotification::getUserId, userId)
                .eq(SysNotification::getIsRead, 0));
        return n == null ? 0 : n;
    }

    @Override
    public void markRead(Long id, Long userId) {
        notificationMapper.markRead(id, userId);
    }

    @Override
    public void markAllRead(Long userId) {
        notificationMapper.markAllRead(userId);
    }

    private static String cut(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
