package ru.mentee.power.crm.demo.config;

import org.springframework.boot.actuate.autoconfigure.security.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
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
 * <p>Публичные эндпоинты — Swagger UI / OpenAPI-спека (загрузка без токена). Все бизнес-ручки
 * ({@code /api/**}) требуют валидного JWT.
 *
 * <p>Actuator живёт на отдельном internal-only порту {@code management.server.port=8081} (ADR-025).
 * Поскольку Spring Boot 3 актуальный {@code ManagementWebSecurityAutoConfiguration} условно не
 * активируется при наличии user {@code SecurityFilterChain} bean, наш основной chain покрывает
 * actuator endpoints и блокирует их JWT-фильтром. Канонический фикс: отдельный chain с
 * {@code @Order(HIGHEST_PRECEDENCE)} и matcher {@link
 * EndpointRequest.to("health","info","prometheus","refresh")} — пропускает все actuator-пути без
 * auth. K8s probes и Prometheus-scrape ходят без JWT по ClusterIP, наружу через Ingress порт 8081
 * не торчит.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

  /**
   * Отдельный chain под actuator-эндпоинты. {@code @Order(HIGHEST_PRECEDENCE)} гарантирует, что
   * этот chain пробуется ПЕРВЫМ; matcher {@link
   * EndpointRequest.to("health","info","prometheus","refresh")} ловит только actuator-пути ({@code
   * /actuator/**}), остальные запросы падают в основной chain ниже. Безопасно: actuator слушает на
   * ClusterIP-only порту 8081 (helm-chart не делает IngressRoute).
   */
  @Bean
  @Order(Ordered.HIGHEST_PRECEDENCE)
  public SecurityFilterChain actuatorSecurityFilterChain(HttpSecurity http) throws Exception {
    return http.securityMatcher(EndpointRequest.to("health", "info", "prometheus", "refresh"))
        .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
        .csrf(csrf -> csrf.disable())
        .build();
  }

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
                    // загружается без токена, вход через кнопку «Authorize» → Keycloak.
                    .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
                    .permitAll()
                    // Actuator пропускается через actuatorSecurityFilterChain выше
                    // (@Order HIGHEST_PRECEDENCE) — досюда actuator-запросы не доходят.
                    .anyRequest()
                    .authenticated())
        // Проверка JWT через issuer-uri из application.yaml
        .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> {}));

    return http.build();
  }
}
