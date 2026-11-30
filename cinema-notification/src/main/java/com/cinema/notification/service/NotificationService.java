package com.cinema.notification.service;

import com.cinema.common.api.PageResult;
import com.cinema.common.exception.BizException;
import com.cinema.common.exception.ErrorCode;
import com.cinema.notification.dto.NotificationView;
import com.cinema.notification.entity.Notification;
import com.cinema.notification.mapper.NotificationMapper;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final int TITLE_MAX = 64;
    private static final int CONTENT_MAX = 255;

    private final NotificationMapper notificationMapper;

    public void handle(JsonNode envelope) {
        String eventId = envelope.path("eventId").asText(null);
        String type = envelope.path("type").asText(null);
        JsonNode data = envelope.path("data");
        long userId = data.path("userId").asLong(0);
        if (eventId == null || type == null || userId <= 0) {
            throw new IllegalArgumentException("invalid order event envelope");
        }

        String title = titleOf(type);
        String content = truncate(contentOf(type, data), CONTENT_MAX);
        int inserted = notificationMapper.insertIgnore(eventId, userId, type, truncate(title, TITLE_MAX), content);
        if (inserted == 0) {
            log.info("duplicate notification ignored, eventId={}, userId={}", eventId, userId);
        } else {
            log.info("notification created, eventId={}, userId={}, type={}", eventId, userId, type);
        }
    }

    public PageResult<NotificationView> listMine(long userId, int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 50);
        long total = notificationMapper.countByUser(userId);
        List<NotificationView> records = notificationMapper
                .pageByUser(userId, (safePage - 1) * safeSize, safeSize)
                .stream()
                .map(NotificationView::of)
                .toList();
        return new PageResult<>(total, records);
    }

    public long unreadCount(long userId) {
        return notificationMapper.countUnread(userId);
    }

    public void markRead(long userId, long id) {
        if (notificationMapper.markRead(id, userId) == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "通知不存在");
        }
    }

    public int markAllRead(long userId) {
        return notificationMapper.markAllRead(userId);
    }

    private String titleOf(String type) {
        return switch (type) {
            case "ORDER_PAID" -> "购票成功";
            case "ORDER_CLOSED" -> "订单已关闭";
            case "ORDER_REFUND_REQUESTED" -> "退款已受理";
            case "ORDER_REFUNDED" -> "退款成功";
            default -> "订单通知";
        };
    }

    private String contentOf(String type, JsonNode data) {
        String orderNo = data.path("orderNo").asText("-");
        String movie = data.path("movieTitle").asText("-");
        String startTime = data.path("startTime").asText("-").replace('T', ' ');
        String hallName = data.path("hallName").asText("-");
        String seats = data.path("seatLabels").asText("-");
        String amount = data.path("amount").asText("-");
        String reason = data.path("reason").asText("");
        return switch (type) {
            case "ORDER_PAID" -> "《%s》%s %s %s，金额 %s 元，订单号 %s。"
                    .formatted(movie, startTime, hallName, seats, amount, orderNo);
            case "ORDER_CLOSED" -> "订单 %s（《%s》%s）已关闭，座位已释放%s。"
                    .formatted(orderNo, movie, seats, "TIMEOUT".equals(reason) ? "（超时未支付）" : "");
            case "ORDER_REFUND_REQUESTED" -> "订单 %s（《%s》%s）退款 %s 元已受理，将原路退回。"
                    .formatted(orderNo, movie, seats, amount);
            case "ORDER_REFUNDED" -> "订单 %s（《%s》%s）退款 %s 元已原路退回。"
                    .formatted(orderNo, movie, seats, amount);
            default -> "订单 %s 状态更新：%s。".formatted(orderNo, type);
        };
    }

    private String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}
