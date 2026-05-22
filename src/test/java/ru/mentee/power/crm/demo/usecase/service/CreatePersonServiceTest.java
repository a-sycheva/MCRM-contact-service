package ru.mentee.power.crm.demo.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.mentee.power.crm.demo.domain.exception.DuplicateEmailException;
import ru.mentee.power.crm.demo.domain.model.Person;
import ru.mentee.power.crm.demo.usecase.port.input.CreatePersonCommand;
import ru.mentee.power.crm.demo.usecase.port.output.PersonEventPublisherPort;
import ru.mentee.power.crm.demo.usecase.port.output.PersonRepositoryPort;

/**
 * Unit-тест для {@link CreatePersonService}.
 *
 * <p>Тест изолирован от Spring и базы данных — {@link PersonRepositoryPort} замокирован через
 * Mockito. Именно так и должна тестироваться бизнес-логика в гексагональной архитектуре: без
 * инфраструктурных зависимостей.
 *
 * <p>Соглашение нейминга MCRM: unit-тесты суффикс {@code *Test} (без Spring context).
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("CreatePersonService — unit-тесты бизнес-логики")
class CreatePersonServiceTest {

  @Mock private PersonRepositoryPort personRepository;

  @Mock private PersonEventPublisherPort eventPublisher;

  @InjectMocks private CreatePersonService createPersonService;

  @Test
  @DisplayName("Успешное создание персоны: id и createdAt генерируются автоматически")
  void create_shouldReturnSavedPerson_whenEmailIsUnique() {
    // Arrange
    CreatePersonCommand command =
        new CreatePersonCommand("Иван Иванов", "ivan@example.com", "+7-999-000-00-00");

    when(personRepository.existsByEmail("ivan@example.com")).thenReturn(false);
    // Стаб: возвращаем тот же объект, который передан в save (имитируем идемпотентное сохранение)
    when(personRepository.save(any(Person.class))).thenAnswer(inv -> inv.getArgument(0));

    // Act
    Person result = createPersonService.create(command);

    // Assert
    assertThat(result.getId()).isNotNull();
    assertThat(result.getFullName()).isEqualTo("Иван Иванов");
    assertThat(result.getEmail()).isEqualTo("ivan@example.com");
    assertThat(result.getPhone()).isEqualTo("+7-999-000-00-00");
    assertThat(result.getCreatedAt()).isNotNull();

    verify(personRepository).existsByEmail("ivan@example.com");
    verify(personRepository).save(any(Person.class));
  }

  @Test
  @DisplayName("Дублирующийся email: выбрасывает DuplicateEmailException, сохранение не вызывается")
  void create_shouldThrowDuplicateEmailException_whenEmailAlreadyExists() {
    // Arrange
    CreatePersonCommand command =
        new CreatePersonCommand("Другой Человек", "ivan@example.com", null);

    when(personRepository.existsByEmail("ivan@example.com")).thenReturn(true);

    // Act & Assert
    assertThatThrownBy(() -> createPersonService.create(command))
        .isInstanceOf(DuplicateEmailException.class)
        .hasMessageContaining("ivan@example.com");

    // При дублирующемся email сохранение не должно происходить
    verify(personRepository, never()).save(any());
  }
}
