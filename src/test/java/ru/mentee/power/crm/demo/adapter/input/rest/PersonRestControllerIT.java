package ru.mentee.power.crm.demo.adapter.input.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Limit;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.mentee.power.crm.demo.adapter.output.persistence.OutboxEntity;
import ru.mentee.power.crm.demo.adapter.output.persistence.OutboxJpaRepository;

/**
 * Интеграционный тест REST API персон.
 *
 * <p>Поднимает полный Spring context + PostgreSQL через Testcontainers. Consul и Vault отключены
 * профилем {@code test} (см. {@code application-test.yaml}).
 *
 * <p>JWT аутентификация мокируется через Spring Security Test {@code jwt()} post-processor —
 * настоящий Keycloak не нужен.
 *
 * <p>Соглашение нейминга MCRM: интеграционные тесты суффикс {@code *IT}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
@DisplayName("PersonRestController — интеграционные тесты")
class PersonRestControllerIT {

  @Container
  static PostgreSQLContainer<?> postgres =
      new PostgreSQLContainer<>("postgres:16-alpine")
          .withDatabaseName("demo_test")
          .withUsername("demo")
          .withPassword("demo_secret");

  /** Переопределяем DataSource Spring Boot на адрес Testcontainers PostgreSQL. */
  @DynamicPropertySource
  static void overrideDataSourceProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", postgres::getJdbcUrl);
    registry.add("spring.datasource.username", postgres::getUsername);
    registry.add("spring.datasource.password", postgres::getPassword);
  }

  @Autowired private MockMvc mockMvc;

  @Autowired private OutboxJpaRepository outboxRepository;

  @Test
  @DisplayName("POST /api/v1/persons → 201 Created + тело с id")
  void createPerson_shouldReturn201_whenValidRequest() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/persons")
                .with(jwt()) // мок JWT — не нужен реальный Keycloak
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "fullName": "Тест Тестовый",
                      "email": "test-create@example.com",
                      "phone": "+7-999-111-11-11"
                    }
                    """))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").isNotEmpty())
        .andExpect(jsonPath("$.fullName").value("Тест Тестовый"))
        .andExpect(jsonPath("$.email").value("test-create@example.com"))
        .andExpect(jsonPath("$.phone").value("+7-999-111-11-11"))
        .andExpect(jsonPath("$.createdAt").isNotEmpty());
  }

  @Test
  @DisplayName("POST /api/v1/persons дубль email → 409 Conflict")
  void createPerson_shouldReturn409_whenEmailDuplicate() throws Exception {
    String body =
        """
        {
          "fullName": "Дубль Иванов",
          "email": "duplicate@example.com"
        }
        """;

    // Первый запрос — успех
    mockMvc
        .perform(
            post("/api/v1/persons")
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isCreated());

    // Второй запрос с тем же email — конфликт
    mockMvc
        .perform(
            post("/api/v1/persons")
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.status").value(409))
        .andExpect(jsonPath("$.title").value("Конфликт: email уже занят"));
  }

  @Test
  @DisplayName("GET /api/v1/persons/{id} → 200 OK")
  void getPerson_shouldReturn200_whenPersonExists() throws Exception {
    // Создаём персону
    String created =
        mockMvc
            .perform(
                post("/api/v1/persons")
                    .with(jwt())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {
                          "fullName": "Получить Этого",
                          "email": "get-test@example.com"
                        }
                        """))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();

    // Извлекаем id из ответа
    String id = created.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");
    assertThat(id).isNotBlank();

    // Получаем по id
    mockMvc
        .perform(get("/api/v1/persons/" + id).with(jwt()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(id))
        .andExpect(jsonPath("$.email").value("get-test@example.com"));
  }

  @Test
  @DisplayName("GET /api/v1/persons/{id} несуществующий id → 404 Not Found")
  void getPerson_shouldReturn404_whenNotFound() throws Exception {
    mockMvc
        .perform(get("/api/v1/persons/" + UUID.randomUUID()).with(jwt()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.title").value("Персона не найдена"));
  }

  @Test
  @DisplayName("POST /api/v1/persons → событие PersonCreated записано в outbox")
  void createPerson_shouldWriteOutboxEvent() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/persons")
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "fullName": "Аутбокс Тест",
                      "email": "outbox-event@example.com"
                    }
                    """))
        .andExpect(status().isCreated());

    // Событие записано в той же транзакции, что и персона. Relay в тестах
    // отключён большим poll-interval — строка остаётся недоставленной.
    List<OutboxEntity> events = outboxRepository.findUnpublished(Limit.of(50));
    assertThat(events).anyMatch(e -> "PersonCreated".equals(e.getEventType()));
  }
}
