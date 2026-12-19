package com.g01.ticket.modules.notify.controller;

import com.g01.ticket.common.result.Result;
import com.g01.ticket.modules.notify.entity.SysNotification;
import com.g01.ticket.modules.notify.service.NotificationService;
import com.g01.ticket.security.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "08-站内通知", description = "消息列表、未读数、标记已读")
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @Operation(summary = "我的消息", description = "最近 50 条，按时间倒序")
    @GetMapping
    public Result<List<SysNotification>> list() {
        return Result.ok(notificationService.mine(UserContext.getUserId()));
    }

    @Operation(summary = "未读消息数", description = "供侧栏角标轮询")
    @GetMapping("/unread-count")
    public Result<Long> unreadCount() {
        return Result.ok(notificationService.unreadCount(UserContext.getUserId()));
    }

    @Operation(summary = "标记单条已读")
    @PutMapping("/{id}/read")
    public Result<Void> markRead(@PathVariable Long id) {
        notificationService.markRead(id, UserContext.getUserId());
        return Result.ok();
    }

    @Operation(summary = "全部标记已读")
    @PutMapping("/read-all")
    public Result<Void> markAllRead() {
        notificationService.markAllRead(UserContext.getUserId());
        return Result.ok();
    }
}
