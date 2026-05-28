package ru.mentee.power.crm.contactservice.adapter.output.messaging;

import ru.mentee.power.crm.contactservice.adapter.output.persistence.entity.OutboxEntity;

/**
 * Доставка одного события outbox во внешний брокер — вторая фаза паттерна Transactional Outbox.
 *
 * <p>Абстрагирует {@code OutboxRelay} от конкретного транспорта. На стенде активна {@link
 * KafkaOutboxDispatcher} (реальная отправка в Kafka), при локальной разработке без брокера — {@link
 * LoggingOutboxDispatcher}. Ровно одна реализация активна одновременно: их
 * {@code @ConditionalOnProperty} на {@code crm.kafka.enabled} взаимоисключающие.
 */
public interface OutboxDispatcher {

  /**
   * Доставляет событие во внешний брокер.
   *
   * @param event строка outbox, готовая к доставке
   */
  void dispatch(OutboxEntity event);
}
