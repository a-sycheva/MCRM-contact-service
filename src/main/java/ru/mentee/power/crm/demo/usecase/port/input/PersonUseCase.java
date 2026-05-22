package ru.mentee.power.crm.demo.usecase.port.input;

import java.util.UUID;
import ru.mentee.power.crm.demo.domain.model.Person;

/**
 * Входной порт сущности «Персона» — все сценарии работы с персоной за одним интерфейсом.
 *
 * <p>Гексагональная архитектура не требует «один сценарий = один интерфейс». Достаточная
 * гранулярность входного порта — один на сущность (агрегат): REST-контроллер зависит от одного
 * интерфейса, реализация одна ({@code PersonService}). Дробить вход на {@code CreatePersonUseCase}
 * + {@code GetPersonUseCase} в учебном сервисе — лишняя церемония.
 *
 * <p>Выходных портов при этом может быть много — они дробятся по назначению инфраструктуры
 * (хранилище, публикация событий, внешние вызовы). См. {@code usecase/port/output}.
 */
public interface PersonUseCase {

  /**
   * Создаёт новую персону в системе.
   *
   * @param command команда с данными новой персоны
   * @return созданная персона со сгенерированными id и createdAt
   * @throws ru.mentee.power.crm.demo.domain.exception.DuplicateEmailException если персона с таким
   *     email уже существует
   */
  Person create(CreatePersonCommand command);

  /**
   * Возвращает персону по идентификатору.
   *
   * @param id идентификатор персоны
   * @return найденная персона
   * @throws ru.mentee.power.crm.demo.domain.exception.PersonNotFoundException если персона не
   *     найдена
   */
  Person getById(UUID id);
}
