package com.cinema.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("payment_record")
public class PaymentRecord {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private String outTradeNo;
    private BigDecimal amount;
    private String channel;
    private String status;
    private LocalDateTime paidAt;
    private String rawCallback;
    private LocalDateTime createdAt;
}
