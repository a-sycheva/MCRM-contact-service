package ru.mentee.power.crm.contactservice.usecase.port.input;

import java.util.UUID;

public interface DeleteCompanyUseCase {
  void deleteCompany(UUID id);
}
