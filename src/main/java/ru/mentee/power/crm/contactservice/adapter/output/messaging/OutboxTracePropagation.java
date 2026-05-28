package ru.mentee.power.crm.contactservice.adapter.output.messaging;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Перенос трейс-контекста через асинхронную границу outbox.
 *
 * <p>Запись события в {@code outbox} и его доставка в брокер разнесены во времени и выполняются в
 * разных потоках (HTTP-поток против потока планировщика). Обычное распространение трейса через
 * thread-local здесь не работает — контекст не переживает эту границу. Поэтому W3C-traceparent
 * исходного трейса сериализуется в строку и сохраняется в колонку {@code outbox.trace_parent}, а
 * поллер восстанавливает его перед доставкой.
 *
 * <p>В результате один трейс в Jaeger связывает POST-запрос, запись в outbox, цикл relay,
 * Kafka-продьюсер и консьюмера — несмотря на асинхронный разрыв.
 */
@Component
public class OutboxTracePropagation {

  /** Имя поля W3C trace-context — то же, что использует Kafka/HTTP-инструментация. */
  private static final String TRACEPARENT = "traceparent";

  private final Tracer tracer;
  private final Propagator propagator;

  public OutboxTracePropagation(Tracer tracer, Propagator propagator) {
    this.tracer = tracer;
    this.propagator = propagator;
  }

  /**
   * Сериализует текущий трейс-контекст в W3C-traceparent.
   *
   * @return строка traceparent активного трейса либо {@code null}, если активного трейса нет
   */
  public String capture() {
    TraceContext ctx = tracer.currentTraceContext().context();
    if (ctx == null) {
      return null;
    }
    Map<String, String> carrier = new HashMap<>();
    propagator.inject(ctx, carrier, Map::put);
    return carrier.get(TRACEPARENT);
  }

  /**
   * Восстанавливает трейс из W3C-traceparent и выполняет {@code action} в дочернем span'е этого
   * трейса. Если {@code traceParent == null} — трейс восстанавливать не из чего, {@code action}
   * выполняется как есть.
   *
   * @param traceParent W3C-traceparent, сохранённый при записи события (может быть {@code null})
   * @param action действие доставки события (отправка в Kafka, отметка publishedAt)
   */
  public void runWithRestoredTrace(String traceParent, Runnable action) {
    if (traceParent == null) {
      action.run();
      return;
    }
    Span span =
        propagator.extract(Map.of(TRACEPARENT, traceParent), Map::get).name("outbox-relay").start();
    try (Tracer.SpanInScope ignored = tracer.withSpan(span)) {
      action.run();
    } finally {
      span.end();
    }
  }
}
