package ru.mentee.power.crm.demo.domain.exception;

import java.util.UUID;

/**
 * Выбрасывается use case, когда персона с заданным id не существует.
 *
 * <p>Чистое доменное исключение — нет зависимостей от Spring или HTTP. REST-адаптер транслирует его
 * в {@code 404 Not Found} через {@code @RestControllerAdvice}.
 */
public class PersonNotFoundException extends RuntimeException {

  private final UUID personId;

  public PersonNotFoundException(UUID personId) {
    super("Персона не найдена: " + personId);
    this.personId = personId;
  }

  public UUID getPersonId() {
    return personId;
  }
}
