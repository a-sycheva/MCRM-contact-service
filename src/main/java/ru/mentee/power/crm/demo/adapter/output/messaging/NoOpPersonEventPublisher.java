package ru.mentee.power.crm.demo.adapter.output.messaging;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import ru.mentee.power.crm.demo.usecase.port.output.PersonEventPublisherPort;

/**
 * Реализация порта публикации событий «по умолчанию» — без Kafka.
 *
 * <p>Активна, когда Kafka выключена ({@code crm.kafka.enabled} не {@code true}). Благодаря ей use
 * case всегда получает реализацию порта, а включение Kafka не меняет бизнес-код.
 */
@Component
public class NoOpPersonEventPublisher implements PersonEventPublisherPort {

  private static final Logger log = LoggerFactory.getLogger(NoOpPersonEventPublisher.class);

  @Override
  public void personCreated(UUID personId) {
    log.debug("Kafka выключена — событие personCreated({}) не публикуется", personId);
  }
}
