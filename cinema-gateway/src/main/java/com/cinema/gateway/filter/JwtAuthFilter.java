package com.cinema.gateway.filter;

import com.cinema.common.security.JwtUser;
import com.cinema.common.security.JwtUtil;
import com.cinema.gateway.support.GatewayResponses;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class JwtAuthFilter implements GlobalFilter, Ordered {

    public static final String ATTR_USER_ID = "gateway.userId";

    private static final String HEADER_USER_ID = "X-User-Id";
    private static final String HEADER_USER_ROLE = "X-User-Role";
    private static final String HEADER_USERNAME = "X-Username";

    private final JwtUtil jwtUtil;

    public JwtAuthFilter(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        String method = request.getMethod().name();

        ServerHttpRequest cleaned = request.mutate()
                .headers(headers -> {
                    headers.remove(HEADER_USER_ID);
                    headers.remove(HEADER_USER_ROLE);
                    headers.remove(HEADER_USERNAME);
                })
                .build();
        ServerWebExchange cleanedExchange = exchange.mutate().request(cleaned).build();

        if ("OPTIONS".equals(method) || isPublic(method, path)) {
            return chain.filter(cleanedExchange);
        }

        String authorization = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return unauthorized(cleanedExchange);
        }

        JwtUser user;
        try {
            user = jwtUtil.parse(authorization.substring(7));
        } catch (Exception e) {
            return unauthorized(cleanedExchange);
        }

        if (path.startsWith("/api/admin/") && !"ADMIN".equals(user.role())) {
            return GatewayResponses.error(cleanedExchange, HttpStatus.FORBIDDEN, 40300, "无权限");
        }

        exchange.getAttributes().put(ATTR_USER_ID, user.userId());
        ServerHttpRequest authed = cleaned.mutate()
                .headers(headers -> {
                    headers.set(HEADER_USER_ID, Long.toString(user.userId()));
                    headers.set(HEADER_USER_ROLE, user.role());
                    headers.set(HEADER_USERNAME, user.username());
                })
                .build();
        return chain.filter(cleanedExchange.mutate().request(authed).build());
    }

    private boolean isPublic(String method, String path) {
        if (path.equals("/actuator/health") || path.equals("/actuator/info")) {
            return true;
        }
        if ("POST".equals(method)
                && (path.equals("/api/auth/login")
                || path.equals("/api/auth/register")
                || path.equals("/api/payments/mock/callback"))) {
            return true;
        }
        return "GET".equals(method) && (matches(path, "/api/movies")
                || matches(path, "/api/screenings")
                || matches(path, "/api/seat-maps"));
    }

    private boolean matches(String path, String prefix) {
        return path.equals(prefix) || path.startsWith(prefix + "/");
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        return GatewayResponses.error(exchange, HttpStatus.UNAUTHORIZED, 40100, "未登录");
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
