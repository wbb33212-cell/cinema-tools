package com.cinema.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("hall_seat")
public class HallSeat {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long hallId;
    private Integer rowNo;
    private Integer colNo;
    private String seatType;
    private BigDecimal priceMultiplier;
    private Integer enabled;
}
