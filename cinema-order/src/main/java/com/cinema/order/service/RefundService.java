package com.cinema.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.cinema.common.exception.BizException;
import com.cinema.common.exception.ErrorCode;
import com.cinema.order.entity.Order;
import com.cinema.order.entity.OrderItem;
import com.cinema.order.entity.RefundRecord;
import com.cinema.order.mapper.OrderItemMapper;
import com.cinema.order.mapper.OrderMapper;
import com.cinema.order.mapper.RefundRecordMapper;
import com.cinema.order.mapper.SeatOccupancyMapper;
import com.cinema.order.payment.MockPaymentGateway;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class RefundService {

    private final RefundRecordMapper refundRecordMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final SeatOccupancyMapper occupancyMapper;
    private final OutboxService outboxService;
    private final MockPaymentGateway paymentGateway;

    @Transactional
    public void createRefund(Order order, String reason) {
        RefundRecord existing = refundRecordMapper.selectLatestByOrderNo(order.getOrderNo());
        if (existing != null) {
            return;
        }
        RefundRecord refund = new RefundRecord();
        refund.setOrderNo(order.getOrderNo());
        refund.setRefundNo(OrderNoGenerator.refundNo());
        refund.setAmount(order.getTotalAmount());
        refund.setReason(reason);
        refund.setStatus("PENDING");
        refund.setRetryCount(0);
        refund.setNextRetryAt(LocalDateTime.now());
        refundRecordMapper.insert(refund);
    }

    @Transactional
    public void processOne(Long refundId) {
        RefundRecord refund = refundRecordMapper.selectById(refundId);
        if (refund == null || "SUCCESS".equals(refund.getStatus())) {
            return;
        }
        try {
            paymentGateway.refund(refund.getOrderNo(), refund.getRefundNo(), refund.getAmount());
            if (refundRecordMapper.markSuccess(refund.getId()) == 0) {
                return;
            }
            Order order = orderMapper.selectOne(Wrappers.lambdaQuery(Order.class)
                    .eq(Order::getOrderNo, refund.getOrderNo()));
            if (order == null) {
                return;
            }
            if (orderMapper.markRefunded(order.getId()) == 0) {
                return;
            }
            occupancyMapper.deleteByOrderId(order.getId());
            List<OrderItem> items = orderItemMapper.selectList(Wrappers.lambdaQuery(OrderItem.class)
                    .eq(OrderItem::getOrderId, order.getId()));
            Map<String, Object> data = OrderEvents.data(order, items);
            data.put("reason", refund.getReason());
            outboxService.publish("order.refunded", "ORDER_REFUNDED", data);
        } catch (Exception e) {
            int retries = refund.getRetryCount() == null ? 0 : refund.getRetryCount();
            long delay = Math.min(300, 5L << Math.min(retries, 6));
            refundRecordMapper.markFailed(refund.getId(), LocalDateTime.now().plusSeconds(delay),
                    truncate(e.getMessage()));
            log.warn("mock refund failed, refundNo={}, retry={}", refund.getRefundNo(), retries, e);
        }
    }

    public List<RefundRecord> listRefunds(String status) {
        LambdaQueryWrapper<RefundRecord> query = Wrappers.lambdaQuery(RefundRecord.class)
                .orderByDesc(RefundRecord::getId)
                .last("LIMIT 100");
        if (status != null && !status.isBlank()) {
            query.eq(RefundRecord::getStatus, status);
        }
        return refundRecordMapper.selectList(query);
    }

    @Transactional
    public void retry(Long refundId) {
        if (refundRecordMapper.resetForRetry(refundId) == 0) {
            throw new BizException(ErrorCode.ORDER_STATE_INVALID, "该退款单无法重新处理");
        }
    }

    private String truncate(String message) {
        if (message == null) {
            return "unknown error";
        }
        return message.length() <= 250 ? message : message.substring(0, 250);
    }
}
