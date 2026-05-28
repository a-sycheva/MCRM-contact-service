package ru.mentee.power.crm.contactservice.usecase.port.input;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import ru.mentee.power.crm.contactservice.usecase.vo.PersonCompanyLinkValueObject;
import ru.mentee.power.crm.contactservice.usecase.vo.PersonWithRoleValueObject;

public interface PersonCompanyLinkUseCase {
  PersonCompanyLinkValueObject createLink(PersonCompanyLinkValueObject vo);

  List<PersonWithRoleValueObject> getPersonsWithRolesByCompanyId(UUID companyId);

  Map<UUID, List<PersonWithRoleValueObject>> getPersonsByCompanyIds(List<UUID> companyIds);

  void deleteLink(UUID id, UUID companyId);

  boolean existsByPersonIdAndCompanyId(UUID id, UUID companyId);
}
