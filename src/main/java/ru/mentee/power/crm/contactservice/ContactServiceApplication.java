package ru.mentee.power.crm.contactservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ContactServiceApplication {

  public static void main(String[] args) {
    SpringApplication.run(ContactServiceApplication.class, args);
  }
}
