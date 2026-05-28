package ru.mentee.power.crm.contactservice.adapter.output.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import ru.mentee.power.crm.contactservice.adapter.output.persistence.entity.OutboxEntity;

/**
 * Доставка событий outbox в режиме локальной разработки — реализация без брокера.
 *
 * <p>Активна при {@code crm.kafka.enabled=false} (значение по умолчанию, в том числе в тестах).
 * Брокера в этом режиме нет, поэтому событие никуда не отправляется — диспетчер только пишет об
 * этом в лог. {@code OutboxRelay} всё равно помечает строку доставленной: для локального запуска
 * это ожидаемое поведение.
 *
 * <p>Это режим разработки, а не продакшн-заглушка: на стенде {@code crm.kafka.enabled=true} и
 * вместо этого бина активна {@link KafkaOutboxDispatcher} с реальной отправкой в Kafka.
 */
@Component
@ConditionalOnProperty(name = "crm.kafka.enabled", havingValue = "false", matchIfMissing = true)
public class LoggingOutboxDispatcher implements OutboxDispatcher {

  private static final Logger log = LoggerFactory.getLogger(LoggingOutboxDispatcher.class);

  @Override
  public void dispatch(OutboxEntity event) {
    log.info(
        "outbox → локальный режим: Kafka выключена (crm.kafka.enabled=false), "
            + "событие {} aggregate={} НЕ отправляется в брокер",
        event.getId(),
        event.getAggregateId());
  }
}
