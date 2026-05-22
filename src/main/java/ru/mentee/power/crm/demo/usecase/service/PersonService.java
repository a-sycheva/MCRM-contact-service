package ru.mentee.power.crm.demo.usecase.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mentee.power.crm.demo.domain.exception.DuplicateEmailException;
import ru.mentee.power.crm.demo.domain.exception.PersonNotFoundException;
import ru.mentee.power.crm.demo.domain.model.Person;
import ru.mentee.power.crm.demo.usecase.port.input.CreatePersonCommand;
import ru.mentee.power.crm.demo.usecase.port.input.PersonUseCase;
import ru.mentee.power.crm.demo.usecase.port.output.PersonEventPublisherPort;
import ru.mentee.power.crm.demo.usecase.port.output.PersonRepositoryPort;

/**
 * Реализация всех сценариев работы с персонами — единственная за входным портом {@link
 * PersonUseCase}.
 *
 * <p>Зависит только от портов (интерфейсов): входной {@link PersonUseCase} и выходные — хранилище и
 * публикация событий. Никаких зависимостей от JPA, HTTP, Kafka.
 *
 * <p>Нейминг: {@code PersonService}, не {@code PersonUseCaseImpl}. Имя отражает роль, а не факт
 * реализации интерфейса.
 */
@Service
public class PersonService implements PersonUseCase {

  private final PersonRepositoryPort personRepository;
  private final PersonEventPublisherPort eventPublisher;

  public PersonService(
      PersonRepositoryPort personRepository, PersonEventPublisherPort eventPublisher) {
    this.personRepository = personRepository;
    this.eventPublisher = eventPublisher;
  }

  @Override
  @Transactional
  public Person create(CreatePersonCommand command) {
    // Бизнес-правило: email уникален. Финальную гарантию даёт UNIQUE-индекс БД
    // (uq_persons_email) — эта проверка лишь возвращает понятный 409 вместо 500.
    if (personRepository.existsByEmail(command.email())) {
      throw new DuplicateEmailException(command.email());
    }

    // Доменный фабричный метод генерирует id и createdAt.
    Person saved =
        personRepository.save(Person.create(command.fullName(), command.email(), command.phone()));

    // ВНИМАНИЕ: это НЕ transactional outbox. Запись в БД и публикация события —
    // два раздельных действия (dual-write): если коммит транзакции упадёт после
    // этой строки, событие уже отправлено — гарантии доставки нет. Надёжная
    // доставка — паттерн Outbox (событие пишется в таблицу outbox в ТОЙ ЖЕ
    // транзакции, отдельный процесс читает её через CDC/поллер); это отдельный
    // модуль курса. Сейчас publisher по умолчанию no-op (crm.kafka.enabled=false).
    eventPublisher.personCreated(saved.getId());

    return saved;
  }

  @Override
  @Transactional(readOnly = true)
  public Person getById(UUID id) {
    return personRepository.findById(id).orElseThrow(() -> new PersonNotFoundException(id));
  }
}
