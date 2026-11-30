package com.cinema.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cinema.order.entity.Order;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OrderMapper extends BaseMapper<Order> {

    @Update("UPDATE orders SET status='PAID', paid_at=#{paidAt} "
            + "WHERE id=#{id} AND status='PENDING_PAYMENT'")
    int markPaid(@Param("id") Long id, @Param("paidAt") LocalDateTime paidAt);

    @Update("UPDATE orders SET status='CLOSED', close_reason=#{reason} "
            + "WHERE id=#{id} AND status='PENDING_PAYMENT'")
    int closeIfPending(@Param("id") Long id, @Param("reason") String reason);

    @Update("UPDATE orders SET status='REFUNDING' WHERE id=#{id} AND status='PAID'")
    int markRefundingFromPaid(@Param("id") Long id);

    @Update("UPDATE orders SET status='REFUNDING' WHERE id=#{id} AND status='CLOSED'")
    int markRefundingFromClosed(@Param("id") Long id);

    @Update("UPDATE orders SET status='REFUNDED' WHERE id=#{id} AND status='REFUNDING'")
    int markRefunded(@Param("id") Long id);

    @Update("UPDATE orders SET status='USED' WHERE id=#{id} AND status='PAID'")
    int markUsed(@Param("id") Long id);

    @Select("SELECT * FROM orders WHERE status='PENDING_PAYMENT' AND expire_at <= NOW() "
            + "ORDER BY id LIMIT #{limit}")
    List<Order> selectExpired(@Param("limit") int limit);
}
