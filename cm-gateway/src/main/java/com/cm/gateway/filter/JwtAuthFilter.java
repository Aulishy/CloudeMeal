package com.cm.gateway.filter;

import com.cm.constant.JwtClaimsConstant;
import com.cm.properties.JwtProperties;
import com.cm.utils.JwtUtil;
import io.jsonwebtoken.Claims;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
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
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@Component
@Slf4j
@EnableConfigurationProperties(JwtProperties.class)
public class JwtAuthFilter implements GlobalFilter, Ordered {

    @Autowired
    private JwtProperties jwtProperties;

    // 路径匹配器
    private final AntPathMatcher antPathMatcher = new AntPathMatcher();

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        // 1. 排除不需要拦截的路径（登录接口）
        if (antPathMatcher.match("/**/employee/login", path) ||
                antPathMatcher.match("/**/user/login", path)||
                antPathMatcher.match("/**/shop/status", path)) {
            return chain.filter(exchange); // 直接放行
        }

        String token = "";
        String secretKey = "";
        String headerKey = "";

        // 2. 判断是管理端请求还是C端用户请求，获取对应的 Token 和 密钥
        if (antPathMatcher.match("/admin/**", path)) {
            token = request.getHeaders().getFirst(jwtProperties.getAdminTokenName());
            secretKey = jwtProperties.getAdminSecretKey();
            headerKey = JwtClaimsConstant.EMP_ID;
        } else if (antPathMatcher.match("/user/**", path)) {
            token = request.getHeaders().getFirst(jwtProperties.getUserTokenName());
            secretKey = jwtProperties.getUserSecretKey();
            headerKey = JwtClaimsConstant.USER_ID;
        } else {
            // 其他不需要鉴权的路径直接放行
            return chain.filter(exchange);
        }

        // 3. 开始校验 JWT
        try {
            log.info("网关开始校验JWT: {}", token);
            Claims claims = JwtUtil.parseJWT(secretKey, token);
            String id = claims.get(headerKey).toString();

            // 4. 校验通过，将解析出的 ID 放入 HTTP 请求头中，传给下游微服务
            ServerHttpRequest mutatedRequest = request.mutate()
                    .header("X-User-Id", id)
                    .build();

            return chain.filter(exchange.mutate().request(mutatedRequest).build());

        } catch (Exception e) {
            log.error("JWT校验失败: {}", e.getMessage());
            // 校验失败，返回 401 状态码
            ServerHttpResponse response = exchange.getResponse();
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return response.setComplete();
        }
    }

    /**
     * 设置过滤器优先级，数字越小优先级越高
     */
    @Override
    public int getOrder() {
        return 0;
    }
}