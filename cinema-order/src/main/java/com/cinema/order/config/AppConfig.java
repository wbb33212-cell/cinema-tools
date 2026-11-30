package com.cinema.order.config;

import com.cinema.order.payment.HmacSigner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.script.DefaultRedisScript;

@Configuration
@EnableConfigurationProperties({OrderProperties.class, PaymentProperties.class, OutboxProperties.class})
public class AppConfig {

    @Bean
    public DefaultRedisScript<Long> acquireSeatsScript() {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setResultType(Long.class);
        script.setScriptText("""
                local value = ARGV[1]
                local ttl = tonumber(ARGV[2])
                for i = 1, #KEYS do
                  if redis.call('EXISTS', KEYS[i]) == 1 then
                    return 0
                  end
                end
                for i = 1, #KEYS do
                  redis.call('SET', KEYS[i], value, 'PX', ttl)
                end
                return 1
                """);
        return script;
    }

    @Bean
    public DefaultRedisScript<Long> releaseSeatsScript() {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setResultType(Long.class);
        script.setScriptText("""
                for i = 1, #KEYS do
                  if redis.call('GET', KEYS[i]) == ARGV[1] then
                    redis.call('DEL', KEYS[i])
                  end
                end
                return 1
                """);
        return script;
    }

    @Bean
    public HmacSigner hmacSigner(PaymentProperties properties) {
        return new HmacSigner(properties.mockSecret());
    }
}
