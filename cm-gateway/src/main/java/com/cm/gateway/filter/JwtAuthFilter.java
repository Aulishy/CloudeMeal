package com.cm.gateway.filter;

import com.cm.constant.JwtClaimsConstant;
import com.cm.properties.JwtProperties;
import com.cm.utils.JwtUtil;
import io.jsonwebtoken.Claims;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
@Slf4j
@EnableConfigurationProperties(JwtProperties.class)
public class JwtAuthFilter implements GlobalFilter, Ordered {

    private static final String LOAD_TEST_USER_ID_HEADER = "X-Load-Test-User-Id";
    private static final String USER_ID_HEADER = "X-User-Id";

    @Autowired
    private JwtProperties jwtProperties;

    @Value("${cm.auth.load-test-enabled:false}")
    private boolean loadTestEnabled;

    private final AntPathMatcher antPathMatcher = new AntPathMatcher();

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        if (antPathMatcher.match("/**/employee/login", path)
                || antPathMatcher.match("/**/user/login", path)
                || antPathMatcher.match("/**/shop/status", path)) {
            return chain.filter(exchange);
        }

        String token;
        String secretKey;
        String headerKey;

        if (antPathMatcher.match("/admin/**", path)) {
            token = request.getHeaders().getFirst(jwtProperties.getAdminTokenName());
            secretKey = jwtProperties.getAdminSecretKey();
            headerKey = JwtClaimsConstant.EMP_ID;
        } else if (antPathMatcher.match("/user/**", path)) {
            if (loadTestEnabled) {
                String loadTestUserId = request.getHeaders().getFirst(LOAD_TEST_USER_ID_HEADER);
                if (loadTestUserId != null && loadTestUserId.matches("\\d+")) {
                    ServerHttpRequest mutatedRequest = request.mutate()
                            .headers(headers -> headers.remove(USER_ID_HEADER))
                            .header(USER_ID_HEADER, loadTestUserId)
                            .build();
                    log.warn("Load-test auth enabled, bypassing user JWT for path={}, userId={}", path, loadTestUserId);
                    return chain.filter(exchange.mutate().request(mutatedRequest).build());
                }
            }

            token = request.getHeaders().getFirst(jwtProperties.getUserTokenName());
            secretKey = jwtProperties.getUserSecretKey();
            headerKey = JwtClaimsConstant.USER_ID;
        } else {
            return chain.filter(exchange);
        }

        try {
            Claims claims = JwtUtil.parseJWT(secretKey, token);
            String id = claims.get(headerKey).toString();
            ServerHttpRequest mutatedRequest = request.mutate()
                    .header(USER_ID_HEADER, id)
                    .build();
            return chain.filter(exchange.mutate().request(mutatedRequest).build());
        } catch (Exception e) {
            log.error("JWT validation failed: {}", e.getMessage());
            ServerHttpResponse response = exchange.getResponse();
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return response.setComplete();
        }
    }

    @Override
    public int getOrder() {
        return 0;
    }
}
