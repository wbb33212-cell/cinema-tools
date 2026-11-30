package com.cinema.notification.controller;

import com.cinema.common.api.PageResult;
import com.cinema.common.api.Result;
import com.cinema.common.exception.BizException;
import com.cinema.common.exception.ErrorCode;
import com.cinema.notification.dto.NotificationView;
import com.cinema.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping("/my")
    public Result<PageResult<NotificationView>> my(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                                   @RequestParam(defaultValue = "1") int page,
                                                   @RequestParam(defaultValue = "10") int size) {
        return Result.ok(notificationService.listMine(requireUser(userId), page, size));
    }

    @GetMapping("/unread-count")
    public Result<Long> unreadCount(@RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return Result.ok(notificationService.unreadCount(requireUser(userId)));
    }

    @PostMapping("/{id}/read")
    public Result<Void> read(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                             @PathVariable long id) {
        notificationService.markRead(requireUser(userId), id);
        return Result.ok();
    }

    @PostMapping("/read-all")
    public Result<Integer> readAll(@RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return Result.ok(notificationService.markAllRead(requireUser(userId)));
    }

    private long requireUser(Long userId) {
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "未登录");
        }
        return userId;
    }
}
