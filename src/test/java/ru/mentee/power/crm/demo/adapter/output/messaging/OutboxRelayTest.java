package ru.mentee.power.crm.demo.adapter.output.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.mentee.power.crm.demo.adapter.output.persistence.OutboxEntity;
import ru.mentee.power.crm.demo.adapter.output.persistence.OutboxJpaRepository;

/**
 * Unit-тест поллера {@link OutboxRelay}.
 *
 * <p>Репозиторий замокирован — проверяется только логика цикла доставки: недоставленные события
 * помечаются доставленными, пустая пачка не ломает цикл.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("OutboxRelay — unit-тесты поллера outbox")
class OutboxRelayTest {

  @Mock private OutboxJpaRepository outbox;

  @InjectMocks private OutboxRelay relay;

  @Test
  @DisplayName("publishPending: недоставленное событие помечается доставленным")
  void publishPending_marksPending() {
    OutboxEntity event =
        new OutboxEntity(
            UUID.randomUUID(), "Person", UUID.randomUUID(), "PersonCreated", "{}", Instant.now());
    when(outbox.findUnpublished(any())).thenReturn(List.of(event));

    relay.publishPending();

    assertThat(event.getPublishedAt()).isNotNull();
  }

  @Test
  @DisplayName("publishPending: пустая пачка — цикл не падает")
  void publishPending_emptyBatch() {
    when(outbox.findUnpublished(any())).thenReturn(List.of());

    relay.publishPending();
  }
}
