package ru.mentee.power.crm.demo.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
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
 * <p>Публичные эндпоинты — только Actuator health/info (для проб K8s / ArgoCD rollout). Все
 * бизнес-ручки ({@code /api/**}) требуют валидного JWT.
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
                    // Actuator probes открыты для K8s liveness/readiness.
                    // /actuator/prometheus — для cluster-scrape Prometheus'ом из
                    // observability-namespace (ClusterIP, наружу не выставлен).
                    .requestMatchers(
                        HttpMethod.GET,
                        "/actuator/health",
                        "/actuator/info",
                        "/actuator/prometheus")
                    .permitAll()
                    // Swagger UI и OpenAPI-спецификация открыты: страница документации
                    // загружается без токена, вход выполняется уже из неё (кнопка
                    // «Authorize» → Keycloak).
                    .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
                    .permitAll()
                    // Всё остальное требует JWT
                    .anyRequest()
                    .authenticated())
        // Проверка JWT через issuer-uri из application.yaml
        .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> {}));

    return http.build();
  }
}
