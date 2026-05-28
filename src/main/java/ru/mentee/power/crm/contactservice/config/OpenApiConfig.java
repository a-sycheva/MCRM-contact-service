package ru.mentee.power.crm.contactservice.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI-описание contact-service для Swagger UI.
 *
 * <p>Свою схему авторизации Swagger UI здесь не объявляет: вход в стенд выполняет demo-gateway — он
 * закрыт Keycloak и редиректит браузер на страницу входа ещё до Swagger UI. Войдя один раз,
 * пользователь обращается к ручкам напрямую («Try it out»): gateway подставляет токен в downstream
 * фильтром TokenRelay.
 */
@Configuration
public class OpenApiConfig {

  @Bean
  public OpenAPI demoServiceOpenApi() {
    return new OpenAPI()
        .info(
            new Info()
                .title("contact-service API")
                .version("v1")
                .description(
                    "CRM-сервис DevStand. Доступ к стенду — через вход Keycloak "
                        + "(страница входа открывается автоматически до Swagger UI)."));
  }
}
