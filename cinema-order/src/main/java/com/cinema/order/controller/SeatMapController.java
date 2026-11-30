package com.cinema.order.controller;

import com.cinema.common.api.Result;
import com.cinema.order.dto.SeatMapView;
import com.cinema.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/seat-maps")
@RequiredArgsConstructor
public class SeatMapController {

    private final OrderService orderService;

    @GetMapping("/{screeningId}")
    public Result<SeatMapView> seatMap(@PathVariable Long screeningId) {
        return Result.ok(orderService.seatMap(screeningId));
    }
}
