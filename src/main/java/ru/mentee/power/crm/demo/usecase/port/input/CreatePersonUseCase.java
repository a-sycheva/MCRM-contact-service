package ru.mentee.power.crm.demo.usecase.port.input;

import ru.mentee.power.crm.demo.domain.model.Person;

/**
 * Входной порт: создание персоны.
 *
 * <p>Интерфейс находится в слое usecase — именно здесь, а не в адаптере. REST-контроллер зависит от
 * этого интерфейса, а не от конкретной реализации.
 *
 * <p>Соглашение нейминга MCRM: входные порты называются «{Глагол}{Сущность}UseCase».
 */
public interface CreatePersonUseCase {

  /**
   * Создаёт новую персону в системе.
   *
   * @param command команда с данными новой персоны
   * @return созданная персона с сгенерированным id и временем создания
   * @throws ru.mentee.power.crm.demo.domain.exception.DuplicateEmailException если персона с таким
   *     email уже существует
   */
  Person create(CreatePersonCommand command);
}
