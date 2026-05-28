package ru.mentee.power.crm.contactservice.adapter.output.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.stereotype.Component;
import ru.mentee.power.crm.contactservice.adapter.output.persistence.entity.OutboxEntity;
import ru.mentee.power.crm.contactservice.config.KafkaConfig;

/**
 * Доставка событий outbox в Kafka — реализация для стенда.
 *
 * <p>Активна при {@code crm.kafka.enabled=true}. Реально отправляет событие в топик {@link
 * KafkaConfig#PERSON_EVENTS_TOPIC}: ключ сообщения — id агрегата (события одной персоны попадают в
 * один партишн и сохраняют порядок), значение — JSON-payload строки outbox.
 *
 * <p>{@code KafkaOperations} инструментирован Micrometer (в {@code application.yaml} включён {@code
 * spring.kafka.template.observation-enabled}): traceparent уходит в заголовки сообщения, поэтому
 * span Kafka-продьюсера встраивается в трейс, восстановленный {@link OutboxRelay}.
 */
@Component
@ConditionalOnProperty(name = "crm.kafka.enabled", havingValue = "true")
public class KafkaOutboxDispatcher implements OutboxDispatcher {

  private static final Logger log = LoggerFactory.getLogger(KafkaOutboxDispatcher.class);

  private final KafkaOperations<String, String> kafkaOperations;

  public KafkaOutboxDispatcher(KafkaOperations<String, String> kafkaOperations) {
    this.kafkaOperations = kafkaOperations;
  }

  @Override
  public void dispatch(OutboxEntity event) {
    kafkaOperations.send(
        KafkaConfig.PERSON_EVENTS_TOPIC, event.getAggregateId().toString(), event.getPayload());
    log.info(
        "outbox → Kafka: событие {} отправлено в топик {}",
        event.getId(),
        KafkaConfig.PERSON_EVENTS_TOPIC);
  }
}
