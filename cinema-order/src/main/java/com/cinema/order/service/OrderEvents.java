package com.cinema.order.service;

import com.cinema.order.entity.Order;
import com.cinema.order.entity.OrderItem;
import com.cinema.order.payment.HmacSigner;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class OrderEvents {

    private OrderEvents() {
    }

    public static Map<String, Object> data(Order order, List<OrderItem> items) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("orderNo", order.getOrderNo());
        data.put("userId", order.getUserId());
        data.put("movieTitle", order.getMovieTitle());
        data.put("hallName", order.getHallName());
        data.put("startTime", order.getStartTime().toString());
        data.put("seatLabels", items.stream()
                .map(item -> item.getRowNo() + "排" + item.getColNo() + "座")
                .collect(Collectors.joining("、")));
        data.put("amount", HmacSigner.canonical(order.getTotalAmount()));
        return data;
    }
}
