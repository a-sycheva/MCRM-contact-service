package ru.mentee.power.crm.contactservice.adapter.input.messaging;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import ru.mentee.power.crm.contactservice.config.KafkaConfig;

/**
 * Демо-консьюмер событий о персонах — входной адаптер.
 *
 * <p>Активен при {@code crm.kafka.enabled=true}. Демонстрирует приём сообщения; в реальном сервисе
 * обработчик вызывал бы use case. {@code traceId} продолжается из заголовков сообщения (Micrometer
 * observation), поэтому цепочка producer → consumer видна одним трейсом в Jaeger.
 */
@Component
@ConditionalOnProperty(name = "crm.kafka.enabled", havingValue = "true")
public class PersonEventKafkaListener {

  private static final Logger log = LoggerFactory.getLogger(PersonEventKafkaListener.class);

  @KafkaListener(topics = KafkaConfig.PERSON_EVENTS_TOPIC)
  public void onPersonEvent(ConsumerRecord<String, String> record) {
    log.info("Получено событие person: key={} value={}", record.key(), record.value());
  }
}
