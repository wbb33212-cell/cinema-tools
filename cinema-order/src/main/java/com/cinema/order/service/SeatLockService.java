package com.cinema.order.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

@Slf4j
@Service
public class SeatLockService {

    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> acquireSeatsScript;
    private final DefaultRedisScript<Long> releaseSeatsScript;

    public SeatLockService(StringRedisTemplate redisTemplate,
                           @Qualifier("acquireSeatsScript") DefaultRedisScript<Long> acquireSeatsScript,
                           @Qualifier("releaseSeatsScript") DefaultRedisScript<Long> releaseSeatsScript) {
        this.redisTemplate = redisTemplate;
        this.acquireSeatsScript = acquireSeatsScript;
        this.releaseSeatsScript = releaseSeatsScript;
    }

    public boolean tryLock(long screeningId, List<Long> seatIds, String orderNo, Duration ttl) {
        List<String> keys = seatIds.stream().map(seatId -> key(screeningId, seatId)).toList();
        try {
            Long result = redisTemplate.execute(acquireSeatsScript, keys, orderNo, Long.toString(ttl.toMillis()));
            return result != null && result == 1L;
        } catch (DataAccessException e) {
            log.warn("redis unavailable, fallback to seat_occupancy unique index: {}", e.getMessage());
            return true;
        }
    }

    public void unlock(long screeningId, List<Long> seatIds, String orderNo) {
        if (seatIds.isEmpty()) {
            return;
        }
        List<String> keys = seatIds.stream().map(seatId -> key(screeningId, seatId)).toList();
        try {
            redisTemplate.execute(releaseSeatsScript, keys, orderNo);
        } catch (DataAccessException e) {
            log.warn("redis unavailable while unlocking seats: {}", e.getMessage());
        }
    }

    private String key(long screeningId, long seatId) {
        return "cinema:seat:" + screeningId + ":" + seatId;
    }
}
