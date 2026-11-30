package com.cinema.gateway.filter;

import com.cinema.gateway.support.GatewayResponses;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.util.List;

@Component
public class RateLimitFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);

    private static final String LUA = """
            local key = KEYS[1]
            local now = tonumber(ARGV[1])
            local rate = tonumber(ARGV[2])
            local capacity = tonumber(ARGV[3])
            local cost = tonumber(ARGV[4])
            local ttl = tonumber(ARGV[5])
            local data = redis.call('HMGET', key, 'tokens', 'ts')
            local tokens = tonumber(data[1])
            local ts = tonumber(data[2])
            if tokens == nil then tokens = capacity end
            if ts == nil then ts = now end
            local delta = math.max(0, now - ts) / 1000
            tokens = math.min(capacity, tokens + delta * rate)
            local allowed = 0
            if tokens >= cost then
              tokens = tokens - cost
              allowed = 1
            end
            redis.call('HSET', key, 'tokens', tokens, 'ts', now)
            redis.call('PEXPIRE', key, ttl)
            return allowed
            """;

    private static final DefaultRedisScript<Long> SCRIPT = new DefaultRedisScript<>(LUA, Long.class);

    private final ReactiveStringRedisTemplate redisTemplate;

    @Value("${app.rate-limit.enabled:true}")
    private boolean enabled;

    @Value("${app.rate-limit.rate:20}")
    private int rate;

    @Value("${app.rate-limit.capacity:40}")
    private int capacity;

    @Value("${app.rate-limit.ttl-seconds:60}")
    private int ttlSeconds;

    public RateLimitFilter(ReactiveStringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        if (!enabled || path.startsWith("/actuator")) {
            return chain.filter(exchange);
        }

        Object userId = exchange.getAttribute(JwtAuthFilter.ATTR_USER_ID);
        String identity = userId != null ? "user:" + userId : "ip:" + remoteIp(exchange);
        String key = "cinema:rate:" + identity;
        long now = System.currentTimeMillis();
        List<String> args = List.of(Long.toString(now), Integer.toString(rate),
                Integer.toString(capacity), "1", Long.toString(ttlSeconds * 1000L));

        return redisTemplate.execute(SCRIPT, List.of(key), args)
                .next()
                .defaultIfEmpty(1L)
                .onErrorResume(e -> {
                    log.warn("rate limiter unavailable, fail-open: {}", e.getMessage());
                    return Mono.just(1L);
                })
                .flatMap(allowed -> allowed == 1L
                        ? chain.filter(exchange)
                        : GatewayResponses.error(exchange, HttpStatus.TOO_MANY_REQUESTS, 42900, "请求过于频繁，请稍后再试"));
    }

    private String remoteIp(ServerWebExchange exchange) {
        InetSocketAddress address = exchange.getRequest().getRemoteAddress();
        return address == null || address.getAddress() == null
                ? "unknown"
                : address.getAddress().getHostAddress();
    }

    @Override
    public int getOrder() {
        return -90;
    }
}
