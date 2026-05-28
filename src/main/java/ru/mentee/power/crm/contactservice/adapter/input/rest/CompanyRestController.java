package ru.mentee.power.crm.contactservice.adapter.input.rest;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import ru.mentee.power.crm.contactservice.adapter.input.rest.api.CompaniesApi;
import ru.mentee.power.crm.contactservice.adapter.input.rest.dto.CompanyResponse;
import ru.mentee.power.crm.contactservice.adapter.input.rest.dto.CreateCompanyRequest;
import ru.mentee.power.crm.contactservice.adapter.input.rest.dto.ListCompanies200Response;
import ru.mentee.power.crm.contactservice.adapter.input.rest.dto.PersonWithRole;
import ru.mentee.power.crm.contactservice.adapter.input.rest.dto.UpdateCompanyRequest;
import ru.mentee.power.crm.contactservice.adapter.input.rest.mapper.CompanyRestMapper;
import ru.mentee.power.crm.contactservice.adapter.input.rest.mapper.PersonWithRoleMapper;
import ru.mentee.power.crm.contactservice.domain.model.Company;
import ru.mentee.power.crm.contactservice.usecase.port.input.CreateCompanyUseCase;
import ru.mentee.power.crm.contactservice.usecase.port.input.DeleteCompanyUseCase;
import ru.mentee.power.crm.contactservice.usecase.port.input.GetCompanyUseCase;
import ru.mentee.power.crm.contactservice.usecase.port.input.PersonCompanyLinkUseCase;
import ru.mentee.power.crm.contactservice.usecase.port.input.UpdateCompanyUseCase;

@RestController
@RequiredArgsConstructor
public class CompanyRestController implements CompaniesApi {
  private final CreateCompanyUseCase createCompanyUseCase;
  private final GetCompanyUseCase getCompanyUseCase;
  private final DeleteCompanyUseCase deleteCompanyUseCase;
  private final UpdateCompanyUseCase updateCompanyUseCase;
  private final PersonCompanyLinkUseCase personCompanyLinkUseCase;
  private final CompanyRestMapper mapper;
  private final PersonWithRoleMapper personWithRoleMapper;

  @Override
  public ResponseEntity<CompanyResponse> createCompany(CreateCompanyRequest request) {
    Company company = mapper.toDomain(request);
    Company createdCompany =
        createCompanyUseCase.create(
            company, request.getPersonId(), request.getRole().toString(), request.getTitle());

    CompanyResponse response = mapper.toResponse(createdCompany);
    List<PersonWithRole> personList =
        personCompanyLinkUseCase.getPersonsWithRolesByCompanyId(createdCompany.getId()).stream()
            .map(personWithRoleMapper::toDataTransferObject)
            .collect(Collectors.toList());
    response.setPersons(personList);

    URI uri = URI.create("/api/v1/companies/" + createdCompany.getId());
    return ResponseEntity.created(uri).body(response);
  }

  @Override
  public ResponseEntity<Void> deleteCompany(UUID id) {
    deleteCompanyUseCase.deleteCompany(id);
    return ResponseEntity.noContent().build();
  }

  @Override
  public ResponseEntity<ListCompanies200Response> listCompanies(
      String name, Integer page, Integer size) {
    int pageNum = 0;
    if (page != null) {
      pageNum = page;
    }
    int pageSize = 20;
    if (size != null) {
      pageSize = size;
    }
    PageRequest pageable = PageRequest.of(pageNum, pageSize);

    Page<Company> companyPage = getCompanyUseCase.findByNamePageable(name, pageable);

    List<UUID> companyIds =
        companyPage.getContent().stream().map(Company::getId).collect(Collectors.toList());

    Map<UUID, List<PersonWithRole>> personsByCompany =
        personCompanyLinkUseCase.getPersonsByCompanyIds(companyIds).entrySet().stream()
            .collect(
                Collectors.toMap(
                    Map.Entry::getKey,
                    entry ->
                        entry.getValue().stream()
                            .map(personWithRoleMapper::toDataTransferObject)
                            .collect(Collectors.toList())));

    List<CompanyResponse> contentList = new ArrayList<>();

    for (Company company : companyPage.getContent()) {

      CompanyResponse companyResponse = mapper.toResponse(company);

      List<PersonWithRole> persons = personsByCompany.get(company.getId());
      if (persons == null) {
        persons = Collections.emptyList();
      }

      companyResponse.setPersons(persons);
      contentList.add(companyResponse);
    }

    ListCompanies200Response response = new ListCompanies200Response();
    response.setContent(contentList);
    response.setPage(pageNum);
    response.setSize(pageSize);
    response.setTotalElements(companyPage.getTotalElements());
    response.setTotalPages(companyPage.getTotalPages());

    return ResponseEntity.ok().body(response);
  }

  @Override
  public ResponseEntity<CompanyResponse> updateCompany(
      UUID id, UpdateCompanyRequest updateCompanyRequest) {
    Company company = getCompanyUseCase.findById(id);
    mapper.updateEntity(updateCompanyRequest, company);
    Company updatedCompany = updateCompanyUseCase.updateCompany(id, company);
    return ResponseEntity.ok().body(mapper.toResponse(updatedCompany));
  }

  @Override
  public ResponseEntity<CompanyResponse> getCompanyById(UUID id) {
    Company company = getCompanyUseCase.findById(id);
    CompanyResponse response = mapper.toResponse(company);

    List<PersonWithRole> personList =
        personCompanyLinkUseCase.getPersonsWithRolesByCompanyId(id).stream()
            .map(personWithRoleMapper::toDataTransferObject)
            .collect(Collectors.toList());
    response.setPersons(personList);

    return ResponseEntity.ok().body(response);
  }
}
