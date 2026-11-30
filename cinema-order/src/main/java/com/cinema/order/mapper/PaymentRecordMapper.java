package com.cinema.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cinema.order.entity.PaymentRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface PaymentRecordMapper extends BaseMapper<PaymentRecord> {

    @Update("UPDATE payment_record SET status='SUCCESS', paid_at=#{paidAt}, raw_callback=#{rawCallback} "
            + "WHERE out_trade_no=#{outTradeNo} AND status='CREATED'")
    int markSuccess(@Param("outTradeNo") String outTradeNo,
                    @Param("paidAt") LocalDateTime paidAt,
                    @Param("rawCallback") String rawCallback);

    @Select("SELECT * FROM payment_record WHERE order_no=#{orderNo} AND status='CREATED' "
            + "ORDER BY id DESC LIMIT 1")
    PaymentRecord selectPendingByOrderNo(@Param("orderNo") String orderNo);
}
