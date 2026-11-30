package com.cinema.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cinema.order.entity.OutboxEvent;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OutboxEventMapper extends BaseMapper<OutboxEvent> {

    @Select("SELECT * FROM outbox_event WHERE status IN ('NEW','FAILED') "
            + "AND retry_count < #{maxRetry} AND next_retry_at <= NOW() ORDER BY id LIMIT #{limit}")
    List<OutboxEvent> selectDue(@Param("maxRetry") int maxRetry, @Param("limit") int limit);

    @Update("UPDATE outbox_event SET status='SENT', sent_at=NOW() WHERE id=#{id} AND status <> 'SENT'")
    int markSent(@Param("id") Long id);

    @Update("UPDATE outbox_event SET status='FAILED', retry_count=retry_count+1, "
            + "next_retry_at=#{nextRetryAt} WHERE id=#{id} AND status <> 'SENT'")
    int markFailed(@Param("id") Long id, @Param("nextRetryAt") LocalDateTime nextRetryAt);
}
