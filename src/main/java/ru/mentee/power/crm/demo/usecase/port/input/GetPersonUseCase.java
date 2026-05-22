package ru.mentee.power.crm.demo.usecase.port.input;

import java.util.UUID;
import ru.mentee.power.crm.demo.domain.model.Person;

/**
 * Входной порт: получение персоны по идентификатору.
 *
 * @throws ru.mentee.power.crm.demo.domain.exception.PersonNotFoundException если персона не найдена
 */
public interface GetPersonUseCase {

  Person getById(UUID id);
}
