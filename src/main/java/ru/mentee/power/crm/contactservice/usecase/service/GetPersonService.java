package ru.mentee.power.crm.contactservice.usecase.service;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import ru.mentee.power.crm.contactservice.domain.exception.EntityNotFoundException;
import ru.mentee.power.crm.contactservice.domain.exception.ValidationException;
import ru.mentee.power.crm.contactservice.domain.model.Person;
import ru.mentee.power.crm.contactservice.usecase.port.input.GetPersonUseCase;
import ru.mentee.power.crm.contactservice.usecase.port.output.PersonOutPort;

@Service
@RequiredArgsConstructor
public class GetPersonService implements GetPersonUseCase {
  private final PersonOutPort personOutPort;

  @Override
  public Person findById(UUID id) {
    return personOutPort.findById(id).orElseThrow(() -> EntityNotFoundException.forPerson(id));
  }

  @Override
  public Page<Person> findByEmailPageable(String email, Pageable pageable) {
    if (pageable.getPageSize() >= 100) {
      throw new ValidationException("Size must be less than or equal to 100");
    }
    return personOutPort.findByEmailPageable(email, pageable);
  }

  @Override
  public Person findByEmail(String email) {
    return personOutPort
        .findByEmail(email)
        .orElseThrow(() -> EntityNotFoundException.forPerson(email));
  }
}
