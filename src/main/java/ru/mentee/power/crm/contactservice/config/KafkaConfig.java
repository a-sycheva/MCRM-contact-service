package ru.mentee.power.crm.contactservice.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Конфигурация Kafka демо-сервиса.
 *
 * <p>Активна только при {@code crm.kafka.enabled=true}, поэтому unit- и интеграционные тесты (где
 * брокер недоступен) контекст не ломают. На стенде флаг включается через Consul KV или переменную
 * окружения {@code CRM_KAFKA_ENABLED}.
 */
@Configuration
@EnableKafka
@ConditionalOnProperty(name = "crm.kafka.enabled", havingValue = "true")
public class KafkaConfig {

  /** Демо-топик. Схема имён топиков на стенде: {@code <team>.<env>.<событие>}. */
  public static final String PERSON_EVENTS_TOPIC = "t26q2n2.dev.person-events";

  /** KafkaAdmin создаёт топик при старте (нужен ACL {@code create} на префиксе команды). */
  @Bean
  NewTopic personEventsTopic() {
    return TopicBuilder.name(PERSON_EVENTS_TOPIC).partitions(1).replicas(1).build();
  }
}
