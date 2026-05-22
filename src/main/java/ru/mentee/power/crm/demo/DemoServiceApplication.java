package ru.mentee.power.crm.demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Точка входа demo-service — учебного эталонного микросервиса CRM.
 *
 * <p>{@code @EnableScheduling} включает {@code @Scheduled}-методы — нужен поллеру {@code
 * OutboxRelay}, который доставляет события из таблицы outbox.
 */
@SpringBootApplication
@EnableScheduling
public class DemoServiceApplication {

  public static void main(String[] args) {
    SpringApplication.run(DemoServiceApplication.class, args);
  }
}
