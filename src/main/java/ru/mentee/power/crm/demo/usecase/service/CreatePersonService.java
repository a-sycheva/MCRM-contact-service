package ru.mentee.power.crm.demo.usecase.service;

import org.springframework.stereotype.Service;
import ru.mentee.power.crm.demo.domain.exception.DuplicateEmailException;
import ru.mentee.power.crm.demo.domain.model.Person;
import ru.mentee.power.crm.demo.usecase.port.input.CreatePersonCommand;
import ru.mentee.power.crm.demo.usecase.port.input.CreatePersonUseCase;
import ru.mentee.power.crm.demo.usecase.port.output.PersonEventPublisherPort;
import ru.mentee.power.crm.demo.usecase.port.output.PersonRepositoryPort;

/**
 * Реализация use case «Создать персону».
 *
 * <p>Зависит только от входного порта и выходных портов (интерфейсы): хранилище и публикация
 * событий. Никаких зависимостей от JPA, HTTP, Kafka — только бизнес-правила.
 *
 * <p>Нейминг: {@code Create{Сущность}Service}, не {@code CreatePersonUseCaseImpl}. Имя отражает
 * роль, а не факт реализации интерфейса.
 */
@Service
public class CreatePersonService implements CreatePersonUseCase {

  private final PersonRepositoryPort personRepository;
  private final PersonEventPublisherPort eventPublisher;

  public CreatePersonService(
      PersonRepositoryPort personRepository, PersonEventPublisherPort eventPublisher) {
    this.personRepository = personRepository;
    this.eventPublisher = eventPublisher;
  }

  @Override
  public Person create(CreatePersonCommand command) {
    // Бизнес-правило: email должен быть уникальным в системе
    if (personRepository.existsByEmail(command.email())) {
      throw new DuplicateEmailException(command.email());
    }

    // Доменный фабричный метод генерирует id и createdAt
    Person person = Person.create(command.fullName(), command.email(), command.phone());
    Person saved = personRepository.save(person);

    // Доменное событие: реализация порта — Kafka или no-op (зависит от crm.kafka.enabled)
    eventPublisher.personCreated(saved.getId());

    return saved;
  }
}
