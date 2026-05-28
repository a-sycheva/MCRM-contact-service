package ru.mentee.power.crm.contactservice.adapter.output.messaging;

import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.mentee.power.crm.contactservice.adapter.output.persistence.entity.OutboxEntity;
import ru.mentee.power.crm.contactservice.adapter.output.persistence.repository.OutboxJpaRepository;

/**
 * Поллер таблицы {@code outbox} — вторая половина паттерна Transactional Outbox.
 *
 * <p>По расписанию ({@code crm.outbox.poll-interval}) выбирает недоставленные события, доставляет
 * их во внешний брокер и помечает доставленными. Запись в outbox и доставка разнесены во времени:
 * запись атомарна с бизнес-данными (гарантия сохранности), доставка — асинхронна и идемпотентно
 * повторяется на следующем цикле, если упала.
 *
 * <p>Доставка реальная: её делает {@link OutboxDispatcher}. На стенде ({@code
 * crm.kafka.enabled=true}) это {@link KafkaOutboxDispatcher} — событие уходит в топик Kafka; при
 * локальной разработке без брокера — {@link LoggingOutboxDispatcher}.
 *
 * <p>Трейс не обрывается на асинхронной границе: каждое событие несёт W3C-traceparent исходного
 * запроса (колонка {@code outbox.trace_parent}), {@link OutboxTracePropagation} восстанавливает по
 * нему трейс — Kafka-отправка из relay идёт тем же трейсом, что и POST-запрос, записавший событие.
 */
@Component
public class OutboxRelay {

  private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

  /** Размер пачки за один цикл поллинга — ограничивает нагрузку на БД и брокер. */
  private static final int BATCH_SIZE = 100;

  private final OutboxJpaRepository outbox;
  private final OutboxDispatcher dispatcher;
  private final OutboxTracePropagation tracePropagation;

  public OutboxRelay(
      OutboxJpaRepository outbox,
      OutboxDispatcher dispatcher,
      OutboxTracePropagation tracePropagation) {
    this.outbox = outbox;
    this.dispatcher = dispatcher;
    this.tracePropagation = tracePropagation;
  }

  /**
   * Цикл доставки. {@code @Transactional}: изменённые сущности ({@code markPublished}) сбрасываются
   * в БД при коммите метода. Интервал — {@code crm.outbox.poll-interval} (мс).
   */
  @Scheduled(fixedDelayString = "${crm.outbox.poll-interval:5000}")
  @Transactional
  public void publishPending() {
    List<OutboxEntity> pending = outbox.findUnpublished(Limit.of(BATCH_SIZE));
    if (pending.isEmpty()) {
      return;
    }
    Instant now = Instant.now();
    for (OutboxEntity event : pending) {
      // Восстанавливаем трейс исходного запроса: доставка и отметка publishedAt
      // выполняются дочерним span'ом того же трейса, что POST → запись в outbox.
      // Событие УЖЕ durable в outbox — при сбое доставки оно повторится на следующем цикле.
      tracePropagation.runWithRestoredTrace(
          event.getTraceParent(),
          () -> {
            dispatcher.dispatch(event);
            event.markPublished(now);
          });
    }
    log.info("outbox-relay: доставлено событий за цикл — {}", pending.size());
  }
}
