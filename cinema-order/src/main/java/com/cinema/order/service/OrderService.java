package com.cinema.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cinema.common.api.PageResult;
import com.cinema.common.api.Result;
import com.cinema.common.exception.BizException;
import com.cinema.common.exception.ErrorCode;
import com.cinema.order.client.MovieClient;
import com.cinema.order.client.MovieScreening;
import com.cinema.order.client.MovieSeat;
import com.cinema.order.config.OrderProperties;
import com.cinema.order.dto.CreateOrderRequest;
import com.cinema.order.dto.OrderItemView;
import com.cinema.order.dto.OrderView;
import com.cinema.order.dto.SeatMapView;
import com.cinema.order.dto.SeatView;
import com.cinema.order.entity.Order;
import com.cinema.order.entity.OrderItem;
import com.cinema.order.entity.SeatOccupancy;
import com.cinema.order.mapper.OrderItemMapper;
import com.cinema.order.mapper.OrderMapper;
import com.cinema.order.mapper.SeatOccupancyMapper;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final SeatOccupancyMapper occupancyMapper;
    private final MovieClient movieClient;
    private final SeatLockService seatLockService;
    private final OutboxService outboxService;
    private final OrderProperties orderProperties;
    private final TransactionTemplate transactionTemplate;

    public OrderView create(long userId, CreateOrderRequest request) {
        List<Long> seatIds = request.seatIds().stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();
        if (seatIds.isEmpty() || seatIds.size() > orderProperties.maxSeatsPerOrder()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请选择 1-" + orderProperties.maxSeatsPerOrder() + " 个座位");
        }

        MovieScreening screening = fetchScreening(request.screeningId());
        if (!"SCHEDULED".equals(screening.status())) {
            throw new BizException(ErrorCode.SCREENING_UNAVAILABLE, "该场次已停售");
        }
        if (screening.startTime().isBefore(LocalDateTime.now().plusMinutes(5))) {
            throw new BizException(ErrorCode.SCREENING_UNAVAILABLE, "距开场不足 5 分钟，停止售票");
        }

        Map<Long, MovieSeat> seatMap = fetchSeats(screening.id());
        List<MovieSeat> chosen = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (Long seatId : seatIds) {
            MovieSeat seat = seatMap.get(seatId);
            if (seat == null) {
                throw new BizException(ErrorCode.BAD_REQUEST, "座位不属于该场次");
            }
            chosen.add(seat);
            total = total.add(seat.price());
        }
        BigDecimal totalAmount = total.setScale(2, RoundingMode.HALF_UP);

        String orderNo = OrderNoGenerator.orderNo();
        Duration lockTtl = Duration.ofMinutes(orderProperties.seatLockTtlMinutes());
        if (!seatLockService.tryLock(screening.id(), seatIds, orderNo, lockTtl)) {
            throw new BizException(ErrorCode.SEAT_TAKEN, "座位已被他人锁定");
        }

        boolean success = false;
        try {
            OrderView view = transactionTemplate.execute(status -> {
                LocalDateTime now = LocalDateTime.now();
                Order order = new Order();
                order.setOrderNo(orderNo);
                order.setUserId(userId);
                order.setScreeningId(screening.id());
                order.setMovieId(screening.movieId());
                order.setMovieTitle(screening.movieTitle());
                order.setHallName(screening.hallName());
                order.setStartTime(screening.startTime());
                order.setSeatCount(chosen.size());
                order.setTotalAmount(totalAmount);
                order.setStatus("PENDING_PAYMENT");
                order.setExpireAt(now.plusMinutes(orderProperties.expireMinutes()));
                order.setCreatedAt(now);
                order.setUpdatedAt(now);
                orderMapper.insert(order);

                List<OrderItem> items = new ArrayList<>();
                for (MovieSeat seat : chosen) {
                    OrderItem item = new OrderItem();
                    item.setOrderId(order.getId());
                    item.setSeatId(seat.seatId());
                    item.setRowNo(seat.rowNo());
                    item.setColNo(seat.colNo());
                    item.setSeatType(seat.seatType());
                    item.setUnitPrice(seat.price().setScale(2, RoundingMode.HALF_UP));
                    orderItemMapper.insert(item);
                    items.add(item);

                    SeatOccupancy occupancy = new SeatOccupancy();
                    occupancy.setScreeningId(screening.id());
                    occupancy.setSeatId(seat.seatId());
                    occupancy.setOrderId(order.getId());
                    occupancy.setStatus("LOCKED");
                    occupancyMapper.insert(occupancy);
                }
                return toView(order, items);
            });
            success = true;
            return view;
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.SEAT_TAKEN, "座位已被抢购，请重新选座");
        } finally {
            if (!success) {
                seatLockService.unlock(screening.id(), seatIds, orderNo);
            }
        }
    }

    public SeatMapView seatMap(long screeningId) {
        MovieScreening screening = fetchScreening(screeningId);
        Map<Long, MovieSeat> seats = fetchSeats(screeningId);
        Map<Long, String> occupied = occupancyMapper.selectByScreeningId(screeningId).stream()
                .collect(Collectors.toMap(SeatOccupancy::getSeatId,
                        occupancy -> "CONFIRMED".equals(occupancy.getStatus()) ? "SOLD" : "LOCKED"));

        List<SeatView> views = seats.values().stream()
                .sorted(Comparator.comparing(MovieSeat::rowNo).thenComparing(MovieSeat::colNo))
                .map(seat -> new SeatView(
                        seat.seatId(),
                        seat.rowNo(),
                        seat.colNo(),
                        seat.seatType(),
                        seat.price(),
                        occupied.getOrDefault(seat.seatId(), "AVAILABLE")))
                .toList();
        int rowCount = seats.values().stream().mapToInt(MovieSeat::rowNo).max().orElse(0);
        int colCount = seats.values().stream().mapToInt(MovieSeat::colNo).max().orElse(0);
        return new SeatMapView(screening.id(), screening.movieTitle(), screening.hallName(),
                screening.startTime(), screening.basePrice(), rowCount, colCount, views);
    }

    public OrderView getMine(long userId, String orderNo) {
        Order order = mustGet(orderNo);
        if (!order.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        return toView(order, itemsOf(order.getId()));
    }

    public PageResult<OrderView> listMine(long userId, String status, int page, int size) {
        Page<Order> pageRequest = new Page<>(Math.max(1, page), Math.min(50, Math.max(1, size)));
        LambdaQueryWrapper<Order> query = Wrappers.lambdaQuery(Order.class)
                .eq(Order::getUserId, userId)
                .orderByDesc(Order::getId);
        if (status != null && !status.isBlank()) {
            query.eq(Order::getStatus, status);
        }
        Page<Order> result = orderMapper.selectPage(pageRequest, query);
        return new PageResult<>(result.getTotal(), toViews(result.getRecords()));
    }

    @Transactional
    public void cancel(long userId, String orderNo) {
        Order order = mustGet(orderNo);
        if (!order.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        if (!doClose(order, "USER_CANCEL")) {
            throw new BizException(ErrorCode.ORDER_STATE_INVALID, "当前订单状态不可取消");
        }
    }

    @Transactional
    public boolean closeIfPending(String orderNo, String reason) {
        Order order = orderMapper.selectOne(Wrappers.lambdaQuery(Order.class)
                .eq(Order::getOrderNo, orderNo));
        if (order == null) {
            return false;
        }
        return doClose(order, reason);
    }

    @Transactional
    public OrderView markUsed(String orderNo) {
        Order order = mustGet(orderNo);
        int updated = orderMapper.markUsed(order.getId());
        if (updated == 0) {
            throw new BizException(ErrorCode.ORDER_STATE_INVALID, "只有已支付订单可以核销");
        }
        return getForAdmin(orderNo);
    }

    public OrderView getForAdmin(String orderNo) {
        Order order = mustGet(orderNo);
        return toView(order, itemsOf(order.getId()));
    }

    public PageResult<OrderView> listForAdmin(String status, int page, int size) {
        Page<Order> pageRequest = new Page<>(Math.max(1, page), Math.min(100, Math.max(1, size)));
        LambdaQueryWrapper<Order> query = Wrappers.lambdaQuery(Order.class).orderByDesc(Order::getId);
        if (status != null && !status.isBlank()) {
            query.eq(Order::getStatus, status);
        }
        Page<Order> result = orderMapper.selectPage(pageRequest, query);
        return new PageResult<>(result.getTotal(), toViews(result.getRecords()));
    }

    private boolean doClose(Order order, String reason) {
        int updated = orderMapper.closeIfPending(order.getId(), reason);
        if (updated == 0) {
            return false;
        }
        occupancyMapper.deleteByOrderId(order.getId());
        List<OrderItem> items = itemsOf(order.getId());
        seatLockService.unlock(order.getScreeningId(),
                items.stream().map(OrderItem::getSeatId).toList(), order.getOrderNo());

        Map<String, Object> data = OrderEvents.data(order, items);
        data.put("reason", reason);
        outboxService.publish("order.closed", "ORDER_CLOSED", data);
        return true;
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

    private List<OrderView> toViews(List<Order> orders) {
        if (orders.isEmpty()) {
            return List.of();
        }
        List<Long> ids = orders.stream().map(Order::getId).toList();
        Map<Long, List<OrderItem>> itemsByOrder = orderItemMapper.selectList(
                        Wrappers.lambdaQuery(OrderItem.class).in(OrderItem::getOrderId, ids))
                .stream()
                .collect(Collectors.groupingBy(OrderItem::getOrderId));
        return orders.stream()
                .map(order -> toView(order, itemsByOrder.getOrDefault(order.getId(), List.of())))
                .toList();
    }

    private OrderView toView(Order order, List<OrderItem> items) {
        List<OrderItemView> itemViews = items.stream()
                .map(item -> new OrderItemView(item.getSeatId(), item.getRowNo(), item.getColNo(),
                        item.getSeatType(), item.getUnitPrice()))
                .toList();
        return new OrderView(order.getId(), order.getOrderNo(), order.getUserId(), order.getScreeningId(),
                order.getMovieTitle(), order.getHallName(), order.getStartTime(), order.getSeatCount(),
                order.getTotalAmount(), order.getStatus(), order.getCloseReason(), order.getExpireAt(),
                order.getPaidAt(), order.getCreatedAt(), itemViews);
    }

    private MovieScreening fetchScreening(long screeningId) {
        return call(() -> movieClient.getScreening(screeningId));
    }

    private Map<Long, MovieSeat> fetchSeats(long screeningId) {
        List<MovieSeat> seats = call(() -> movieClient.getSeats(screeningId));
        return seats.stream().collect(Collectors.toMap(MovieSeat::seatId, Function.identity()));
    }

    private <T> T call(Supplier<Result<T>> supplier) {
        Result<T> result;
        try {
            result = supplier.get();
        } catch (FeignException e) {
            if (e.status() == 404) {
                throw new BizException(ErrorCode.SCREENING_UNAVAILABLE, "场次不存在");
            }
            log.error("movie service call failed, status={}", e.status(), e);
            throw new BizException(ErrorCode.DEPENDENCY_UNAVAILABLE, "影片服务暂不可用");
        }
        if (result == null || result.code() != 0 || result.data() == null) {
            throw new BizException(ErrorCode.SCREENING_UNAVAILABLE, "场次信息不可用");
        }
        return result.data();
    }
}
