package ru.mentee.power.crm.demo.usecase.port.output;

import java.util.Optional;
import java.util.UUID;
import ru.mentee.power.crm.demo.domain.model.Person;

/**
 * Выходной порт: абстракция хранилища персон.
 *
 * <p>Use case зависит от этого интерфейса. Конкретная реализация — {@code PersonPersistenceAdapter}
 * в {@code adapter/out/persistence} — использует Spring Data JPA. Use case ничего не знает о JPA
 * или SQL.
 */
public interface PersonRepositoryPort {

  /** Сохраняет персону и возвращает сохранённый экземпляр. */
  Person save(Person person);

  /** Ищет персону по id. */
  Optional<Person> findById(UUID id);

  /** Проверяет наличие персоны с таким email (для контроля уникальности). */
  boolean existsByEmail(String email);
}
