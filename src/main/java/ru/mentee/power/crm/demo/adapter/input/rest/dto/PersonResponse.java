package ru.mentee.power.crm.demo.adapter.input.rest.dto;

import java.time.Instant;
import java.util.UUID;
import ru.mentee.power.crm.demo.domain.model.Person;

/**
 * DTO ответа с данными персоны.
 *
 * <p>Маппинг из доменной модели — статический фабричный метод {@link #from(Person)}. Маппинг —
 * ответственность адаптера, а не домена.
 */
public record PersonResponse(
    UUID id, String fullName, String email, String phone, Instant createdAt) {

  /** Создаёт ответ из доменной модели. */
  public static PersonResponse from(Person person) {
    return new PersonResponse(
        person.getId(),
        person.getFullName(),
        person.getEmail(),
        person.getPhone(),
        person.getCreatedAt());
  }
}
