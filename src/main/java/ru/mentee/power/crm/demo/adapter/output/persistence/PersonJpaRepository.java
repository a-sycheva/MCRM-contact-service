package ru.mentee.power.crm.demo.adapter.output.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA репозиторий для {@link PersonEntity}.
 *
 * <p>Интерфейс используется только внутри {@link PersonPersistenceAdapter}. Use case ничего не
 * знает о его существовании — это деталь реализации адаптера.
 */
interface PersonJpaRepository extends JpaRepository<PersonEntity, UUID> {

  boolean existsByEmail(String email);
}
