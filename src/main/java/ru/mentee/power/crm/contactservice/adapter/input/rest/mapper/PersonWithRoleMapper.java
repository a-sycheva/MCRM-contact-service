package ru.mentee.power.crm.contactservice.adapter.input.rest.mapper;

import org.mapstruct.Mapper;
import ru.mentee.power.crm.contactservice.adapter.input.rest.dto.PersonWithRole;
import ru.mentee.power.crm.contactservice.usecase.vo.PersonWithRoleValueObject;

@Mapper(componentModel = "spring")
public interface PersonWithRoleMapper {

  PersonWithRoleValueObject toValueObject(PersonWithRole dto);

  PersonWithRole toDataTransferObject(PersonWithRoleValueObject vo);
}
