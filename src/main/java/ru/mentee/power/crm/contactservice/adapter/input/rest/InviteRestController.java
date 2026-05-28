package ru.mentee.power.crm.contactservice.adapter.input.rest;

import java.net.URI;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import ru.mentee.power.crm.contactservice.adapter.input.rest.api.InvitesApi;
import ru.mentee.power.crm.contactservice.adapter.input.rest.dto.AcceptInviteRequest;
import ru.mentee.power.crm.contactservice.adapter.input.rest.dto.CompanyResponse;
import ru.mentee.power.crm.contactservice.adapter.input.rest.dto.CreateInviteRequest;
import ru.mentee.power.crm.contactservice.adapter.input.rest.dto.InviteAcceptResponse;
import ru.mentee.power.crm.contactservice.adapter.input.rest.dto.InviteResponse;
import ru.mentee.power.crm.contactservice.adapter.input.rest.dto.PersonWithRole;
import ru.mentee.power.crm.contactservice.adapter.input.rest.mapper.CompanyRestMapper;
import ru.mentee.power.crm.contactservice.adapter.input.rest.mapper.InviteRestMapper;
import ru.mentee.power.crm.contactservice.adapter.input.rest.mapper.PersonRestMapper;
import ru.mentee.power.crm.contactservice.adapter.input.rest.mapper.PersonWithRoleMapper;
import ru.mentee.power.crm.contactservice.domain.model.Invite;
import ru.mentee.power.crm.contactservice.usecase.port.input.GetCompanyUseCase;
import ru.mentee.power.crm.contactservice.usecase.port.input.GetPersonUseCase;
import ru.mentee.power.crm.contactservice.usecase.port.input.InviteUseCase;
import ru.mentee.power.crm.contactservice.usecase.port.input.PersonCompanyLinkUseCase;

@RestController
@RequiredArgsConstructor
public class InviteRestController implements InvitesApi {
  private final InviteRestMapper mapper;
  private final CompanyRestMapper companyMapper;
  private final PersonRestMapper personMapper;
  private final PersonWithRoleMapper personWithRoleMapper;
  private final InviteUseCase useCase;
  private final GetCompanyUseCase getCompanyUseCase;
  private final GetPersonUseCase getPersonUseCase;
  private final PersonCompanyLinkUseCase personCompanyLinkUseCase;

  @Override
  public ResponseEntity<InviteAcceptResponse> acceptInvite(
      String code, AcceptInviteRequest acceptInviteRequest) {
    InviteAcceptResponse response = new InviteAcceptResponse();

    Invite invite =
        useCase.acceptInvite(
            code,
            acceptInviteRequest.getFullName(),
            acceptInviteRequest.getEmail(),
            acceptInviteRequest.getPhone());
    InviteResponse inviteResponse = mapper.toResponse(invite);
    inviteResponse.setCompanyName(getCompanyUseCase.findById(invite.getCompanyId()).getName());

    response.setInvite(inviteResponse);

    CompanyResponse companyResponse =
        companyMapper.toResponse(getCompanyUseCase.findById(invite.getCompanyId()));
    List<PersonWithRole> personList =
        personCompanyLinkUseCase.getPersonsWithRolesByCompanyId(invite.getCompanyId()).stream()
            .map(personWithRoleMapper::toDataTransferObject)
            .collect(Collectors.toList());
    companyResponse.setPersons(personList);
    response.setCompany(companyResponse);

    response.setPerson(personMapper.toResponse(getPersonUseCase.findByEmail(invite.getEmail())));

    return ResponseEntity.ok(response);
  }

  @Override
  public ResponseEntity<InviteResponse> createInvite(CreateInviteRequest createInviteRequest) {
    Invite invite = mapper.toDomain(createInviteRequest);

    InviteResponse response =
        mapper.toResponse(useCase.create(invite, createInviteRequest.getExpiresInHours()));
    URI uri = URI.create("/api/v1/invites/" + response.getId());
    response.setCompanyName(getCompanyUseCase.findById(invite.getCompanyId()).getName());
    return ResponseEntity.created(uri).body(response);
  }

  @Override
  public ResponseEntity<InviteResponse> getInvite(String code) {
    Invite invite = useCase.findByReferralCode(code);
    InviteResponse response = mapper.toResponse(invite);
    response.setCompanyName(getCompanyUseCase.findById(invite.getCompanyId()).getName());
    return ResponseEntity.ok(response);
  }
}
