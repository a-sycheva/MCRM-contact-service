package ru.mentee.power.crm.demo.adapter.output.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * JPA-сущность персоны.
 *
 * <p>Живёт только в слое {@code adapter/out/persistence} — именно здесь допустимы JPA-аннотации.
 * Доменная модель {@code Person} не знает о существовании этого класса.
 *
 * <p>Нет двунаправленных связей и каскадов — сознательное решение для учебного сервиса: проще
 * рассуждать об инвариантах.
 */
@Entity
@Table(name = "persons")
public class PersonEntity {

  @Id
  @Column(name = "id", nullable = false, updatable = false)
  private UUID id;

  @Column(name = "full_name", nullable = false)
  private String fullName;

  @Column(name = "email", nullable = false, unique = true)
  private String email;

  @Column(name = "phone")
  private String phone;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  /** JPA требует конструктор без аргументов. */
  protected PersonEntity() {}

  public PersonEntity(UUID id, String fullName, String email, String phone, Instant createdAt) {
    this.id = id;
    this.fullName = fullName;
    this.email = email;
    this.phone = phone;
    this.createdAt = createdAt;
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
