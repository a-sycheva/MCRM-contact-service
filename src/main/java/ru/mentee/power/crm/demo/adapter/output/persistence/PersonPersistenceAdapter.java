package ru.mentee.power.crm.demo.adapter.output.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import ru.mentee.power.crm.demo.domain.model.Person;
import ru.mentee.power.crm.demo.usecase.port.output.PersonRepositoryPort;

/**
 * Driven-адаптер: реализует {@link PersonRepositoryPort} через Spring Data JPA.
 *
 * <p>Адаптер выполняет маппинг между доменной моделью {@link Person} и JPA-сущностью {@link
 * PersonEntity}. Домен не знает об Entity, Entity не знает о доменной модели — маппинг сосредоточен
 * здесь.
 *
 * <p>Нейминг: {@code PersonPersistenceAdapter} — явно отражает роль (persistence) и слой (adapter),
 * не {@code PersonRepositoryImpl}.
 */
@Component
public class PersonPersistenceAdapter implements PersonRepositoryPort {

  private final PersonJpaRepository jpaRepository;

  public PersonPersistenceAdapter(PersonJpaRepository jpaRepository) {
    this.jpaRepository = jpaRepository;
  }

  @Override
  public Person save(Person person) {
    PersonEntity entity = toEntity(person);
    PersonEntity saved = jpaRepository.save(entity);
    return toDomain(saved);
  }

  @Override
  public Optional<Person> findById(UUID id) {
    return jpaRepository.findById(id).map(this::toDomain);
  }

  @Override
  public boolean existsByEmail(String email) {
    return jpaRepository.existsByEmail(email);
  }

  // ── Маппинг: маппинг — ответственность адаптера (см. development-principles.md) ──

  private PersonEntity toEntity(Person person) {
    return new PersonEntity(
        person.getId(),
        person.getFullName(),
        person.getEmail(),
        person.getPhone(),
        person.getCreatedAt());
  }

  private Person toDomain(PersonEntity entity) {
    return Person.restore(
        entity.getId(),
        entity.getFullName(),
        entity.getEmail(),
        entity.getPhone(),
        entity.getCreatedAt());
  }
}
