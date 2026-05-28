package ru.mentee.power.crm.contactservice.adapter.output.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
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
import ru.mentee.power.crm.contactservice.adapter.output.persistence.entity.OutboxEntity;
import ru.mentee.power.crm.contactservice.adapter.output.persistence.repository.OutboxJpaRepository;

/**
 * Unit-тест поллера {@link OutboxRelay}.
 *
 * <p>Репозиторий, диспетчер доставки и перенос трейс-контекста замокированы — проверяется только
 * логика цикла: недоставленное событие реально передаётся в {@link OutboxDispatcher} и помечается
 * доставленным, пустая пачка цикл не ломает.
 *
 * <p>{@code runWithRestoredTrace} замокирован {@code doAnswer}, который просто выполняет переданный
 * {@code Runnable} — без подъёма реального Micrometer-трейсера в unit-тесте.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("OutboxRelay — unit-тесты поллера outbox")
class OutboxRelayTest {

  @Mock private OutboxJpaRepository outbox;

  @Mock private OutboxDispatcher dispatcher;

  @Mock private OutboxTracePropagation tracePropagation;

  @InjectMocks private OutboxRelay relay;

  /** Заставляет мок {@code runWithRestoredTrace} выполнить переданное действие доставки. */
  private void runActionDirectly() {
    org.mockito.Mockito.doAnswer(
            invocation -> {
              Runnable action = invocation.getArgument(1);
              action.run();
              return null;
            })
        .when(tracePropagation)
        .runWithRestoredTrace(any(), any());
  }

  @Test
  @DisplayName("publishPending: событие доставлено диспетчером и помечено доставленным")
  void publishPending_dispatchesAndMarksPending() {
    OutboxEntity event =
        new OutboxEntity(
            UUID.randomUUID(),
            "Person",
            UUID.randomUUID(),
            "PersonCreated",
            "{}",
            Instant.now(),
            null);
    when(outbox.findUnpublished(any())).thenReturn(List.of(event));
    runActionDirectly();

    relay.publishPending();

    verify(dispatcher).dispatch(event);
    assertThat(event.getPublishedAt()).isNotNull();
  }

  @Test
  @DisplayName("publishPending: пустая пачка — цикл не падает")
  void publishPending_emptyBatch() {
    when(outbox.findUnpublished(any())).thenReturn(List.of());

    relay.publishPending();
  }
}
