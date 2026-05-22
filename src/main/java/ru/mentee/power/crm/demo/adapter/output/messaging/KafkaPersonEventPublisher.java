package ru.mentee.power.crm.demo.adapter.output.messaging;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.stereotype.Component;
import ru.mentee.power.crm.demo.config.KafkaConfig;
import ru.mentee.power.crm.demo.usecase.port.output.PersonEventPublisherPort;

/**
 * Kafka-реализация порта публикации событий о персонах — выходной адаптер.
 *
 * <p>Активна при {@code crm.kafka.enabled=true}; {@code @Primary} — при включённой Kafka use case
 * получает именно её вместо {@code NoOpPersonEventPublisher}.
 *
 * <p>Зависимость объявлена интерфейсом {@link KafkaOperations} (его реализует бин {@code
 * KafkaTemplate}) — так поле не считается «внешне изменяемым» статанализом.
 */
@Component
@Primary
@ConditionalOnProperty(name = "crm.kafka.enabled", havingValue = "true")
public class KafkaPersonEventPublisher implements PersonEventPublisherPort {

  private static final Logger log = LoggerFactory.getLogger(KafkaPersonEventPublisher.class);

  private final KafkaOperations<String, String> kafkaOperations;

  public KafkaPersonEventPublisher(KafkaOperations<String, String> kafkaOperations) {
    this.kafkaOperations = kafkaOperations;
  }

  @Override
  public void personCreated(UUID personId) {
    kafkaOperations.send(KafkaConfig.PERSON_EVENTS_TOPIC, personId.toString(), "created");
    log.info(
        "Опубликовано событие personCreated({}) в топик {}",
        personId,
        KafkaConfig.PERSON_EVENTS_TOPIC);
  }
}
