package ru.mentee.power.crm.contactservice.adapter.output.persistence.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ru.mentee.power.crm.contactservice.adapter.output.persistence.entity.OutboxEntity;

/** Spring Data JPA-репозиторий таблицы {@code outbox}. */
public interface OutboxJpaRepository extends JpaRepository<OutboxEntity, UUID> {

  /**
   * Недоставленные события в порядке появления — вход для поллера {@code OutboxRelay}.
   *
   * @param limit размер пачки за один цикл поллинга
   */
  @Query("select e from OutboxEntity e where e.publishedAt is null order by e.createdAt")
  List<OutboxEntity> findUnpublished(Limit limit);
}
