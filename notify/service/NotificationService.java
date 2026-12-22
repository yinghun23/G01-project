package com.g01.ticket.modules.notify.service;

import com.g01.ticket.modules.notify.entity.SysNotification;
import com.g01.ticket.modules.ticket.write.core.TicketCommand;
import com.g01.ticket.modules.ticket.write.core.TicketRow;

import java.util.List;

public interface NotificationService {

    void notifyUser(Long userId, String type, String title, String content, Long ticketId);

    /** 通知全部启用中的调度员（新工单、待审核账号、超时预警）。 */
    void notifyDispatchers(String type, String title, String content, Long ticketId);

    /** 写流程完成后的事件通知，在门面的同一事务内调用。 */
    void onTicketWritten(TicketCommand cmd, TicketRow before, TicketRow after);

    List<SysNotification> mine(Long userId);

    long unreadCount(Long userId);

    void markRead(Long id, Long userId);

    void markAllRead(Long userId);
}
