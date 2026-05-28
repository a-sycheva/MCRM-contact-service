package ru.mentee.power.crm.contactservice.adapter.output.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * JPA-сущность строки outbox — таблицы паттерна Transactional Outbox.
 *
 * <p>Запись создаётся в ТОЙ ЖЕ транзакции, что и бизнес-данные (см. {@code
 * OutboxPersonEventPublisher}): либо коммитятся обе записи, либо ни одной — это и даёт гарантию,
 * которой нет у наивного dual-write «сохранить в БД, потом отправить в брокер».
 *
 * <p>{@code publishedAt == null} — событие ещё не доставлено во внешний брокер; поллер {@code
 * OutboxRelay} выбирает такие строки, доставляет и проставляет время доставки.
 */
@Entity
@Table(name = "outbox")
public class OutboxEntity {

  @Id
  @Column(name = "id", nullable = false, updatable = false)
  private UUID id;

  /** Тип агрегата-источника события, например {@code Person}. */
  @Column(name = "aggregate_type", nullable = false, updatable = false)
  private String aggregateType;

  /** Идентификатор агрегата-источника. */
  @Column(name = "aggregate_id", nullable = false, updatable = false)
  private UUID aggregateId;

  /** Тип события, например {@code PersonCreated}. */
  @Column(name = "event_type", nullable = false, updatable = false)
  private String eventType;

  /** Полезная нагрузка события (JSON-строка). */
  @Column(name = "payload", nullable = false, updatable = false)
  private String payload;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  /** Время доставки во внешний брокер; {@code null} — ещё не доставлено. */
  @Column(name = "published_at")
  private Instant publishedAt;

  /**
   * W3C-traceparent трейс-контекста на момент записи события (например, трейса POST-запроса).
   * Поллер {@code OutboxRelay} восстанавливает по нему трейс, чтобы асинхронная доставка в брокер
   * шла тем же трейсом, что и исходный запрос. {@code null} — событие записано вне активного
   * трейса.
   */
  @Column(name = "trace_parent", updatable = false)
  private String traceParent;

  /** JPA требует конструктор без аргументов. */
  protected OutboxEntity() {}

  public OutboxEntity(
      UUID id,
      String aggregateType,
      UUID aggregateId,
      String eventType,
      String payload,
      Instant createdAt,
      String traceParent) {
    this.id = id;
    this.aggregateType = aggregateType;
    this.aggregateId = aggregateId;
    this.eventType = eventType;
    this.payload = payload;
    this.createdAt = createdAt;
    this.traceParent = traceParent;
  }

  /** Помечает событие доставленным. Вызывается поллером после успешной отправки. */
  public void markPublished(Instant at) {
    this.publishedAt = at;
  }

  public UUID getId() {
    return id;
  }

  public String getAggregateType() {
    return aggregateType;
  }

  public UUID getAggregateId() {
    return aggregateId;
  }

  public String getEventType() {
    return eventType;
  }

  public String getPayload() {
    return payload;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getPublishedAt() {
    return publishedAt;
  }

  public String getTraceParent() {
    return traceParent;
  }
}
