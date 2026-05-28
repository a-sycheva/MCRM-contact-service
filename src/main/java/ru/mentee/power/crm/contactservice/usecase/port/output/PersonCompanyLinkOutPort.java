package ru.mentee.power.crm.contactservice.usecase.port.output;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import ru.mentee.power.crm.contactservice.usecase.vo.PersonCompanyLinkValueObject;
import ru.mentee.power.crm.contactservice.usecase.vo.PersonWithRoleValueObject;

public interface PersonCompanyLinkOutPort {

  boolean companyHasLinks(UUID companyId);

  PersonCompanyLinkValueObject createLink(UUID personId, UUID companyId, String role, String title);

  List<PersonWithRoleValueObject> findPersonsWithRolesByCompanyId(UUID companyId);

  Map<UUID, List<PersonWithRoleValueObject>> findPersonsWithRolesByCompanyIds(
      List<UUID> companyIds);

  void deleteByPersonIdAndCompanyId(UUID personId, UUID companyId);

  boolean existsByPersonIdAndCompanyId(UUID personId, UUID companyId);
}
