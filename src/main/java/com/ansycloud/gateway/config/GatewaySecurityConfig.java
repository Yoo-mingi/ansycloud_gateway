package com.ansycloud.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.server.ServerWebExchange;

@Configuration
@EnableWebFluxSecurity
public class GatewaySecurityConfig {

    @Bean
    public SecurityWebFilterChain springSecurityFilterChain(ServerHttpSecurity http) {

        // 1. CORS 설정 (개발 환경: 모두 허용)
        http.cors(corsSpec -> corsSpec.configurationSource(new CorsConfigurationSource() {
            @Override
            public CorsConfiguration getCorsConfiguration(ServerWebExchange exchange) {
                CorsConfiguration config = new CorsConfiguration();
                // 🚨 개발계를 위해 모든 Origin, Method, Header를 허용합니다.
                config.addAllowedOrigin("http://localhost:5173");
                config.addAllowedMethod("*");
                config.addAllowedHeader("*");

                // 클라이언트(Next.js)가 JWT를 받을 수 있도록 Authorization 헤더를 노출합니다.
                config.addExposedHeader("Authorization");
                // 자격 증명 허용 (프론트가 JWT를 헤더에 넣어 보낼 때 필요)
                config.setAllowCredentials(true);
                return config;
            }
        }));

        // 2. CSRF 비활성화 (Stateless JWT 기반 환경에서 표준)
        http.csrf(ServerHttpSecurity.CsrfSpec::disable);

        // 3. 인가 설정: 모든 요청에 대한 기본 보안을 해제하고 접근을 허용합니다.
        // 실제 토큰 검증은 CustomAuthFilter에서 전적으로 담당합니다.
        http.authorizeExchange(exchanges -> exchanges.anyExchange().permitAll());

        // 4. 불필요한 기본 인증 메커니즘 비활성화
        http.httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable);

        return http.build();
    }
}