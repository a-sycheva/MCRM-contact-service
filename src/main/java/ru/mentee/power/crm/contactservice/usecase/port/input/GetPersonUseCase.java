package ru.mentee.power.crm.contactservice.usecase.port.input;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import ru.mentee.power.crm.contactservice.domain.model.Person;

public interface GetPersonUseCase {
  Person findById(UUID id);

  Page<Person> findByEmailPageable(String email, Pageable pageable);

  Person findByEmail(String email);
}
