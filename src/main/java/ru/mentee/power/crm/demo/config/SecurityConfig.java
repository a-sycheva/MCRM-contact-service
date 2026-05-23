package ru.mentee.power.crm.demo.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Конфигурация Spring Security — OAuth2 Resource Server (JWT).
 *
 * <p>demo-service не держит сессий: каждый запрос аутентифицируется JWT-токеном, выданным Keycloak.
 * Issuer URI настраивается через Consul (ключ {@code demo.keycloak.issuer-uri}).
 *
 * <p>Публичные эндпоинты на основном порту — только Swagger UI / OpenAPI-спека (загрузка
 * без токена, вход через кнопку «Authorize»). Все бизнес-ручки ({@code /api/**}) требуют
 * валидного JWT.
 *
 * <p>Actuator (health/info/prometheus) живёт на отдельном internal-only порту
 * (management.server.port=8081, ADR-025) — там Spring Security autoconfig
 * отключён через {@code spring.autoconfigure.exclude} → K8s probes и
 * Prometheus-scrape ходят без JWT по ClusterIP, наружу через Ingress этот порт не торчит.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

  @Bean
  public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    http
        // Нет сессий — stateless REST API
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        // CSRF не нужен для stateless API
        .csrf(csrf -> csrf.disable())
        .authorizeHttpRequests(
            auth ->
                auth
                    // Swagger UI и OpenAPI-спецификация открыты: страница документации
                    // загружается без токена, вход выполняется уже из неё (кнопка
                    // «Authorize» → Keycloak).
                    .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
                    .permitAll()
                    // Всё остальное требует JWT.
                    //
                    // Actuator (health/info/prometheus) НЕ матчится здесь: он
                    // живёт на отдельном internal-only порту (management.server.port
                    // в application.yaml), где Spring Security автоконфиг отключён
                    // через spring.autoconfigure.exclude ManagementWebSecurityAutoConfiguration.
                    // K8s probes и Prometheus-scrape ходят на :8081, наружу через
                    // gateway/Ingress этот порт не торчит (см. ADR-025).
                    .anyRequest()
                    .authenticated())
        // Проверка JWT через issuer-uri из application.yaml
        .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> {}));

    return http.build();
  }
}
