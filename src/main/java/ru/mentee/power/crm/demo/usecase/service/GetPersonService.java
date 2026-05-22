package ru.mentee.power.crm.demo.usecase.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import ru.mentee.power.crm.demo.domain.exception.PersonNotFoundException;
import ru.mentee.power.crm.demo.domain.model.Person;
import ru.mentee.power.crm.demo.usecase.port.input.GetPersonUseCase;
import ru.mentee.power.crm.demo.usecase.port.output.PersonRepositoryPort;

/** Реализация use case «Получить персону по id». */
@Service
public class GetPersonService implements GetPersonUseCase {

  private final PersonRepositoryPort personRepository;

  public GetPersonService(PersonRepositoryPort personRepository) {
    this.personRepository = personRepository;
  }

  @Override
  public Person getById(UUID id) {
    return personRepository.findById(id).orElseThrow(() -> new PersonNotFoundException(id));
  }
}
