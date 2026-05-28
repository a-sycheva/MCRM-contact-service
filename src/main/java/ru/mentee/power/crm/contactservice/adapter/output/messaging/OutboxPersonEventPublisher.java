package ru.mentee.power.crm.contactservice.adapter.output.messaging;

import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;
import ru.mentee.power.crm.contactservice.adapter.output.persistence.entity.OutboxEntity;
import ru.mentee.power.crm.contactservice.adapter.output.persistence.repository.OutboxJpaRepository;
import ru.mentee.power.crm.contactservice.usecase.port.output.PersonEventPublisherPort;

/**
 * Реализация выходного порта публикации событий через паттерн Transactional Outbox.
 *
 * <p>Вместо прямой отправки в брокер сохраняет строку в таблицу {@code outbox}. Метод вызывается
 * внутри {@code @Transactional}-сценария {@code PersonService} — строка outbox коммитится В ТОЙ ЖЕ
 * транзакции, что и бизнес-данные. Поэтому событие не может «потеряться»: оно либо зафиксировано
 * вместе с данными, либо откатилось вместе с ними. Это устраняет dual-write-проблему наивного
 * «сохранить в БД, потом отправить в брокер».
 *
 * <p>Фактическую доставку во внешний брокер делает поллер {@link OutboxRelay} — асинхронно, с
 * повтором при сбое.
 */
@Component
public class OutboxPersonEventPublisher implements PersonEventPublisherPort {

  private static final String AGGREGATE_TYPE = "Person";
  private static final String EVENT_TYPE = "PersonCreated";

  private final OutboxJpaRepository outbox;
  private final OutboxTracePropagation tracePropagation;

  public OutboxPersonEventPublisher(
      OutboxJpaRepository outbox, OutboxTracePropagation tracePropagation) {
    this.outbox = outbox;
    this.tracePropagation = tracePropagation;
  }

  @Override
  public void personCreated(UUID personId) {
    // Фиксируем трейс-контекст текущего запроса в строке outbox: доставка событием
    // в брокер пойдёт асинхронно, в другом потоке — relay восстановит трейс по этой строке.
    outbox.save(
        new OutboxEntity(
            UUID.randomUUID(),
            AGGREGATE_TYPE,
            personId,
            EVENT_TYPE,
            "{\"personId\":\"" + personId + "\"}",
            Instant.now(),
            tracePropagation.capture()));
  }
}
