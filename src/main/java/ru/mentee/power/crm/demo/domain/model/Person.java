package ru.mentee.power.crm.demo.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * Доменная модель персоны.
 *
 * <p>Чистый Java-класс — никаких JPA-, Spring- или Jackson-аннотаций. Зависит только от стандартной
 * библиотеки Java. Именно так в гексагональной архитектуре: домен изолирован от инфраструктуры.
 */
public class Person {

  private final UUID id;
  private final String fullName;
  private final String email;
  private final String phone; // может быть null
  private final Instant createdAt;

  private Person(UUID id, String fullName, String email, String phone, Instant createdAt) {
    this.id = id;
    this.fullName = fullName;
    this.email = email;
    this.phone = phone;
    this.createdAt = createdAt;
  }

  /**
   * Фабричный метод — создаёт новую персону с уникальным id и временем создания.
   *
   * <p>Вызывается из use case; инфраструктура не участвует в генерации id.
   */
  public static Person create(String fullName, String email, String phone) {
    return new Person(UUID.randomUUID(), fullName, email, phone, Instant.now());
  }

  /**
   * Восстанавливает персону из хранилища (вызывается persistence-адаптером при маппинге из Entity).
   */
  public static Person restore(
      UUID id, String fullName, String email, String phone, Instant createdAt) {
    return new Person(id, fullName, email, phone, createdAt);
  }

  public UUID getId() {
    return id;
  }

  public String getFullName() {
    return fullName;
  }

  public String getEmail() {
    return email;
  }

  public String getPhone() {
    return phone;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
