package ru.mentee.power.crm.contactservice.adapter.output.persistence.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import ru.mentee.power.crm.contactservice.adapter.output.persistence.entity.CompanyEntity;
import ru.mentee.power.crm.contactservice.domain.model.Company;

@Mapper(componentModel = "spring")
public interface CompanyPersistenceMapper {

  @Mapping(target = "personLinks", ignore = true)
  CompanyEntity toEntity(Company company);

  Company toDomain(CompanyEntity entity);
}
