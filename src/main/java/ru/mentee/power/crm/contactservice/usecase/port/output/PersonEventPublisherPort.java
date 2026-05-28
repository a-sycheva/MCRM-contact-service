package ru.mentee.power.crm.contactservice.usecase.port.output;

import java.util.UUID;

/**
 * Выходной порт: публикация доменных событий о персонах.
 *
 * <p>Use case зависит от этого интерфейса, ничего не зная о Kafka. Реализации — в {@code
 * adapter/output/messaging}: {@code NoOpPersonEventPublisher} (по умолчанию) и {@code
 * KafkaPersonEventPublisher} (при {@code crm.kafka.enabled=true}).
 */
public interface PersonEventPublisherPort {

  /** Публикует событие «персона создана». */
  void personCreated(UUID personId);
}
