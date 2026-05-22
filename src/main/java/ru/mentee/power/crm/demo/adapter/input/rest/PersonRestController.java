package ru.mentee.power.crm.demo.adapter.input.rest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.mentee.power.crm.demo.adapter.input.rest.dto.CreatePersonRequest;
import ru.mentee.power.crm.demo.adapter.input.rest.dto.PersonResponse;
import ru.mentee.power.crm.demo.domain.model.Person;
import ru.mentee.power.crm.demo.usecase.port.input.CreatePersonCommand;
import ru.mentee.power.crm.demo.usecase.port.input.CreatePersonUseCase;
import ru.mentee.power.crm.demo.usecase.port.input.GetPersonUseCase;

/**
 * Driving-адаптер: REST API для работы с персонами.
 *
 * <p>Контроллер зависит только от входных портов (интерфейсов use case). Конкретные реализации
 * (сервисы) внедряются Spring через конструктор — это и есть внедрение зависимостей по интерфейсу.
 *
 * <p>Контроллер не содержит бизнес-логики: валидирует ввод, вызывает use case, маппит результат в
 * DTO.
 */
@RestController
@RequestMapping("/api/v1/persons")
@Tag(name = "Персоны", description = "Создание и получение персон CRM")
public class PersonRestController {

  private final CreatePersonUseCase createPersonUseCase;
  private final GetPersonUseCase getPersonUseCase;

  public PersonRestController(
      CreatePersonUseCase createPersonUseCase, GetPersonUseCase getPersonUseCase) {
    this.createPersonUseCase = createPersonUseCase;
    this.getPersonUseCase = getPersonUseCase;
  }

  /**
   * Создаёт новую персону.
   *
   * <p>{@code @Valid} активирует Bean Validation на request-объекте. При ошибке валидации Spring
   * выбрасывает {@code MethodArgumentNotValidException}, которое обрабатывает {@link
   * RestExceptionHandler}.
   *
   * @return 201 Created + заголовок Location + тело PersonResponse
   */
  @Operation(
      summary = "Создать персону",
      description = "Создаёт персону по имени и email. Email должен быть уникальным (иначе 409).")
  @PostMapping
  public ResponseEntity<PersonResponse> create(@RequestBody @Valid CreatePersonRequest request) {
    CreatePersonCommand command =
        new CreatePersonCommand(request.fullName(), request.email(), request.phone());

    Person created = createPersonUseCase.create(command);
    PersonResponse response = PersonResponse.from(created);

    return ResponseEntity.created(URI.create("/api/v1/persons/" + created.getId())).body(response);
  }

  /**
   * Возвращает персону по идентификатору.
   *
   * @return 200 OK + PersonResponse; 404 если не найдена (через RestExceptionHandler)
   */
  @Operation(
      summary = "Получить персону по id",
      description = "Возвращает персону по UUID. Если персоны нет — 404 (RFC 7807).")
  @GetMapping("/{id}")
  public ResponseEntity<PersonResponse> getById(@PathVariable UUID id) {
    Person person = getPersonUseCase.getById(id);
    return ResponseEntity.ok(PersonResponse.from(person));
  }
}
