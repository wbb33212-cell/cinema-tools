package com.cinema.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cinema.order.entity.SeatOccupancy;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface SeatOccupancyMapper extends BaseMapper<SeatOccupancy> {

    @Update("UPDATE seat_occupancy SET status='CONFIRMED' WHERE order_id=#{orderId}")
    int confirmByOrderId(@Param("orderId") Long orderId);

    @Delete("DELETE FROM seat_occupancy WHERE order_id=#{orderId}")
    int deleteByOrderId(@Param("orderId") Long orderId);

    @Select("SELECT seat_id, status FROM seat_occupancy WHERE screening_id=#{screeningId}")
    List<SeatOccupancy> selectByScreeningId(@Param("screeningId") Long screeningId);
}
