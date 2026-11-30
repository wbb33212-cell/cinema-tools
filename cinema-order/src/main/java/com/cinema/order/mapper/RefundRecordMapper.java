package com.cinema.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cinema.order.entity.RefundRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface RefundRecordMapper extends BaseMapper<RefundRecord> {

    @Update("UPDATE refund_record SET status='SUCCESS', last_error=NULL "
            + "WHERE id=#{id} AND status <> 'SUCCESS'")
    int markSuccess(@Param("id") Long id);

    @Update("UPDATE refund_record SET status='FAILED', retry_count=retry_count+1, "
            + "next_retry_at=#{nextRetryAt}, last_error=#{lastError} "
            + "WHERE id=#{id} AND status <> 'SUCCESS'")
    int markFailed(@Param("id") Long id,
                   @Param("nextRetryAt") LocalDateTime nextRetryAt,
                   @Param("lastError") String lastError);

    @Select("SELECT * FROM refund_record WHERE status IN ('PENDING','FAILED') "
            + "AND retry_count < #{maxRetry} AND next_retry_at <= NOW() ORDER BY id LIMIT #{limit}")
    List<RefundRecord> selectDue(@Param("maxRetry") int maxRetry, @Param("limit") int limit);

    @Select("SELECT * FROM refund_record WHERE order_no=#{orderNo} ORDER BY id DESC LIMIT 1")
    RefundRecord selectLatestByOrderNo(@Param("orderNo") String orderNo);

    @Update("UPDATE refund_record SET status='PENDING', retry_count=0, next_retry_at=NOW(), last_error=NULL "
            + "WHERE id=#{id} AND status <> 'SUCCESS'")
    int resetForRetry(@Param("id") Long id);
}
