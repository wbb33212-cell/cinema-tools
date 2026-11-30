package com.cinema.order.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.cinema.common.exception.BizException;
import com.cinema.common.exception.ErrorCode;
import com.cinema.order.config.PaymentProperties;
import com.cinema.order.dto.MockCallbackRequest;
import com.cinema.order.dto.PrepayResponse;
import com.cinema.order.entity.Order;
import com.cinema.order.entity.OrderItem;
import com.cinema.order.entity.PaymentRecord;
import com.cinema.order.mapper.OrderItemMapper;
import com.cinema.order.mapper.OrderMapper;
import com.cinema.order.mapper.PaymentRecordMapper;
import com.cinema.order.mapper.SeatOccupancyMapper;
import com.cinema.order.payment.HmacSigner;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final PaymentRecordMapper paymentRecordMapper;
    private final SeatOccupancyMapper occupancyMapper;
    private final SeatLockService seatLockService;
    private final OutboxService outboxService;
    private final RefundService refundService;
    private final HmacSigner signer;
    private final PaymentProperties paymentProperties;
    private final ObjectMapper objectMapper;

    @Transactional
    public PrepayResponse prepay(long userId, String orderNo) {
        Order order = mustGet(orderNo);
        if (!order.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        if (!"PENDING_PAYMENT".equals(order.getStatus())) {
            throw new BizException(ErrorCode.ORDER_STATE_INVALID, "当前订单状态不可支付");
        }
        if (order.getExpireAt().isBefore(LocalDateTime.now())) {
            throw new BizException(ErrorCode.ORDER_STATE_INVALID, "订单已超时，请重新选座");
        }

        PaymentRecord payment = paymentRecordMapper.selectPendingByOrderNo(orderNo);
        if (payment == null) {
            payment = new PaymentRecord();
            payment.setOrderNo(orderNo);
            payment.setOutTradeNo(OrderNoGenerator.outTradeNo());
            payment.setAmount(order.getTotalAmount());
            payment.setChannel("MOCK");
            payment.setStatus("CREATED");
            paymentRecordMapper.insert(payment);
        }
        long timestamp = System.currentTimeMillis();
        String sign = signer.sign(payment.getOutTradeNo(), payment.getAmount(), timestamp);
        return new PrepayResponse(payment.getOutTradeNo(), payment.getAmount(), timestamp, sign);
    }

    @Transactional
    public void handleCallback(MockCallbackRequest request) {
        if (!signer.verify(request.outTradeNo(), request.amount(), request.timestamp(), request.sign())) {
            throw new BizException(ErrorCode.PAYMENT_SIGN_INVALID, "支付回调验签失败");
        }
        long skew = Math.abs(System.currentTimeMillis() - request.timestamp());
        if (skew > paymentProperties.callbackWindowSeconds() * 1000L) {
            throw new BizException(ErrorCode.PAYMENT_SIGN_INVALID, "支付回调已过期");
        }

        PaymentRecord payment = paymentRecordMapper.selectOne(Wrappers.lambdaQuery(PaymentRecord.class)
                .eq(PaymentRecord::getOutTradeNo, request.outTradeNo()));
        if (payment == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "支付单不存在");
        }
        if (!HmacSigner.canonical(payment.getAmount()).equals(HmacSigner.canonical(request.amount()))) {
            throw new BizException(ErrorCode.PAYMENT_AMOUNT_MISMATCH, "支付金额不一致");
        }

        LocalDateTime now = LocalDateTime.now();
        int updated = paymentRecordMapper.markSuccess(request.outTradeNo(), now, toJson(request));
        if (updated == 0) {
            return;
        }

        Order order = orderMapper.selectOne(Wrappers.lambdaQuery(Order.class)
                .eq(Order::getOrderNo, payment.getOrderNo()));
        if (order == null) {
            throw new BizException(ErrorCode.ORDER_NOT_FOUND, "订单不存在");
        }

        if (orderMapper.markPaid(order.getId(), now) == 1) {
            occupancyMapper.confirmByOrderId(order.getId());
            List<OrderItem> items = itemsOf(order.getId());
            seatLockService.unlock(order.getScreeningId(),
                    items.stream().map(OrderItem::getSeatId).toList(), order.getOrderNo());
            outboxService.publish("order.paid", "ORDER_PAID", OrderEvents.data(order, items));
            return;
        }

        Order fresh = orderMapper.selectById(order.getId());
        if (fresh != null && "CLOSED".equals(fresh.getStatus())
                && orderMapper.markRefundingFromClosed(fresh.getId()) == 1) {
            refundService.createRefund(fresh, "PAID_AFTER_CLOSE");
            List<OrderItem> items = itemsOf(fresh.getId());
            Map<String, Object> data = OrderEvents.data(fresh, items);
            data.put("reason", "PAID_AFTER_CLOSE");
            outboxService.publish("order.refund_requested", "ORDER_REFUND_REQUESTED", data);
        }
    }

    @Transactional
    public void requestRefund(long userId, String orderNo) {
        Order order = mustGet(orderNo);
        if (!order.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        if (!"PAID".equals(order.getStatus())) {
            throw new BizException(ErrorCode.REFUND_NOT_ALLOWED, "只有已支付订单可以退款");
        }
        if (order.getStartTime().isBefore(LocalDateTime.now())) {
            throw new BizException(ErrorCode.REFUND_NOT_ALLOWED, "影片已开场，不支持退款");
        }
        if (orderMapper.markRefundingFromPaid(order.getId()) == 0) {
            throw new BizException(ErrorCode.ORDER_STATE_INVALID, "当前订单状态不可退款");
        }
        refundService.createRefund(order, "USER_REQUEST");
        List<OrderItem> items = itemsOf(order.getId());
        Map<String, Object> data = OrderEvents.data(order, items);
        data.put("reason", "USER_REQUEST");
        outboxService.publish("order.refund_requested", "ORDER_REFUND_REQUESTED", data);
    }

    private Order mustGet(String orderNo) {
        Order order = orderMapper.selectOne(Wrappers.lambdaQuery(Order.class)
                .eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw new BizException(ErrorCode.ORDER_NOT_FOUND, "订单不存在");
        }
        return order;
    }

    private List<OrderItem> itemsOf(Long orderId) {
        return orderItemMapper.selectList(Wrappers.lambdaQuery(OrderItem.class)
                .eq(OrderItem::getOrderId, orderId)
                .orderByAsc(OrderItem::getId));
    }

    private String toJson(MockCallbackRequest request) {
        try {
            return objectMapper.writeValueAsString(request);
        } catch (JsonProcessingException e) {
            return request.toString();
        }
    }
}
