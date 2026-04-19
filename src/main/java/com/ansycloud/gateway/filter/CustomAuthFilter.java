package com.ansycloud.gateway.filter;

import com.ansycloud.gateway.constants.ApplicationConstants;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

@Component
public class CustomAuthFilter implements GlobalFilter {

    private final Environment env;

    public CustomAuthFilter(Environment env) {
        this.env = env;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        // 🔍 디버깅: 경로 출력
        System.out.println("========================================");
        System.out.println("[CustomAuthFilter] Path: " + path);
        System.out.println("[CustomAuthFilter] All Headers: " + request.getHeaders());

        // /auth/** 경로는 JWT 검증 제외 (login, logout, refresh 등)
        // 또한 All 서비스의 메일 인증 API는 토큰 없이 동작해야 하므로 /api/mailauth/** 경로도 제외합니다.
        if (path.startsWith("/login") || path.startsWith("/api/mailauth") || path.startsWith("/api/mailauth/verify")) {
            System.out.println("[CustomAuthFilter] Auth or MailAuth path - skipping JWT validation: " + path);
            System.out.println("========================================");
            return chain.filter(exchange);
        }

        String authHeader = request.getHeaders().getFirst(ApplicationConstants.JWT_HEADER);

        // 🔍 디버깅: Authorization 헤더 출력
        System.out.println("[CustomAuthFilter] Authorization Header: " + authHeader);
        System.out.println("========================================");

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return onError(exchange, "Missing or invalid Authorization header", HttpStatus.UNAUTHORIZED);
        }

        String jwt = authHeader.substring(7);

        try {
            Claims claims = Jwts.parser()
                    .verifyWith(getSecretKey())
                    .build()
                    .parseSignedClaims(jwt)
                    .getPayload();

            // email을 헤더에 추가하고 JWT 헤더는 제거
            ServerHttpRequest newRequest = request.mutate()
                    .header("X-User-Email", claims.getSubject())  // subject에서 email 추출
                    .headers(httpHeaders -> httpHeaders.remove(ApplicationConstants.JWT_HEADER))
                    .build();

            return chain.filter(exchange.mutate().request(newRequest).build());

        } catch (Exception exception) {
            System.out.println("[CustomAuthFilter] JWT validation failed: " + exception.getMessage());
            return onError(exchange, "Invalid Token: " + exception.getMessage(), HttpStatus.FORBIDDEN);
        }
    }

    private SecretKey getSecretKey() {
        String secret = this.env.getProperty(ApplicationConstants.JWT_SECRET_KEY,
                ApplicationConstants.JWT_SECRET_DEFAULT_VALUE);
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    private Mono<Void> onError(ServerWebExchange exchange, String err, HttpStatus httpStatus) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(httpStatus);
        response.getHeaders().add("Content-Type", "application/json");
        return response.setComplete();
    }
}