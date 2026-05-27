package ru.mentee.power.crm.demo.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.mentee.power.crm.demo.domain.exception.DuplicateEmailException;
import ru.mentee.power.crm.demo.domain.exception.PersonNotFoundException;
import ru.mentee.power.crm.demo.domain.model.Person;
import ru.mentee.power.crm.demo.usecase.port.input.CreatePersonCommand;
import ru.mentee.power.crm.demo.usecase.port.output.PersonEventPublisherPort;
import ru.mentee.power.crm.demo.usecase.port.output.PersonRepositoryPort;

/**
 * Unit-тест для {@link PersonService}.
 *
 * <p>Тест изолирован от Spring и базы данных — выходные порты замокированы через Mockito. Именно
 * так и тестируется бизнес-логика в гексагональной архитектуре: без инфраструктурных зависимостей.
 *
 * <p>Соглашение нейминга MCRM: unit-тесты суффикс {@code *Test} (без Spring context).
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("PersonService — unit-тесты бизнес-логики")
class PersonServiceTest {

  @Mock private PersonRepositoryPort personRepository;

  @Mock private PersonEventPublisherPort eventPublisher;

  @InjectMocks private PersonService personService;

  @Test
  @DisplayName("create: успех — id и createdAt генерируются, событие публикуется")
  void create_shouldReturnSavedPerson_whenEmailIsUnique() {
    CreatePersonCommand command =
        new CreatePersonCommand("Иван Иванов", "ivan@example.com", "+7-999-000-00-00");

    when(personRepository.existsByEmail("ivan@example.com")).thenReturn(false);
    when(personRepository.save(any(Person.class))).thenAnswer(inv -> inv.getArgument(0));

    Person result = personService.create(command);

    assertThat(result.getId()).isNotNull();
    assertThat(result.getFullName()).isEqualTo("Иван Иванов");
    assertThat(result.getEmail()).isEqualTo("ivan@example.com");
    assertThat(result.getPhone()).isEqualTo("+7-999-000-00-00");
    assertThat(result.getCreatedAt()).isNotNull();

    verify(personRepository).existsByEmail("ivan@example.com");
    verify(personRepository).save(any(Person.class));
    verify(eventPublisher).personCreated(result.getId());
  }

  @Test
  @DisplayName("create: дубль email — DuplicateEmailException, save и событие не вызываются")
  void create_shouldThrowDuplicateEmailException_whenEmailAlreadyExists() {
    CreatePersonCommand command =
        new CreatePersonCommand("Другой Человек", "ivan@example.com", null);

    when(personRepository.existsByEmail("ivan@example.com")).thenReturn(true);

    assertThatThrownBy(() -> personService.create(command))
        .isInstanceOf(DuplicateEmailException.class)
        .hasMessageContaining("ivan@example.com");

    verify(personRepository, never()).save(any());
    verify(eventPublisher, never()).personCreated(any());
  }

  @Test
  @DisplayName("getById: персона есть — возвращается")
  void getById_shouldReturnPerson_whenExists() {
    Person person = Person.create("Тест Тестов", "test@example.com", null);
    when(personRepository.findById(person.getId())).thenReturn(Optional.of(person));

    Person result = personService.getById(person.getId());

    assertThat(result).isSameAs(person);
  }

  @Test
  @DisplayName("getById: персоны нет — PersonNotFoundException")
  void getById_shouldThrowNotFound_whenAbsent() {
    UUID id = UUID.randomUUID();
    when(personRepository.findById(id)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> personService.getById(id)).isInstanceOf(PersonNotFoundException.class);
  }
}
