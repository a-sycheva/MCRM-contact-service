package ru.mentee.power.crm.demo.adapter.output.messaging;

import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.mentee.power.crm.demo.adapter.output.persistence.OutboxEntity;
import ru.mentee.power.crm.demo.adapter.output.persistence.OutboxJpaRepository;

/**
 * Поллер таблицы {@code outbox} — вторая половина паттерна Transactional Outbox.
 *
 * <p>По расписанию ({@code crm.outbox.poll-interval}) выбирает недоставленные события, доставляет
 * их во внешний брокер и помечает доставленными. Запись в outbox и доставка разнесены во времени:
 * запись атомарна с бизнес-данными (гарантия сохранности), доставка — асинхронна и идемпотентно
 * повторяется на следующем цикле, если упала.
 *
 * <p>Сейчас «доставка» — это лог: Kafka в demo выключена ({@code crm.kafka.enabled=false}). В
 * модуле Kafka здесь появится реальная отправка в топик; механика поллера и гарантия outbox при
 * этом не меняются.
 */
@Component
public class OutboxRelay {

  private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

  /** Размер пачки за один цикл поллинга — ограничивает нагрузку на БД и брокер. */
  private static final int BATCH_SIZE = 100;

  private final OutboxJpaRepository outbox;

  public OutboxRelay(OutboxJpaRepository outbox) {
    this.outbox = outbox;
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
      // Доставка во внешний брокер. Сейчас — лог; событие УЖЕ durable в outbox,
      // поэтому при сбое доставки оно не теряется — повторится на следующем цикле.
      log.info(
          "outbox → доставлено: {} aggregate={} (event-id={})",
          event.getEventType(),
          event.getAggregateId(),
          event.getId());
      event.markPublished(now);
    }
    log.info("outbox-relay: доставлено событий за цикл — {}", pending.size());
  }
}
