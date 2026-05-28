package ru.mentee.power.crm.contactservice.adapter.input.rest;

import static org.hamcrest.text.MatchesPattern.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.mentee.power.crm.contactservice.adapter.output.persistence.entity.CompanyEntity;
import ru.mentee.power.crm.contactservice.adapter.output.persistence.entity.InviteEntity;
import ru.mentee.power.crm.contactservice.adapter.output.persistence.entity.PersonEntity;
import ru.mentee.power.crm.contactservice.adapter.output.persistence.repository.CompanyJpaRepository;
import ru.mentee.power.crm.contactservice.adapter.output.persistence.repository.InviteJpaRepository;
import ru.mentee.power.crm.contactservice.adapter.output.persistence.repository.LinkJpaRepository;
import ru.mentee.power.crm.contactservice.adapter.output.persistence.repository.PersonJpaRepository;
import ru.mentee.power.crm.contactservice.domain.model.InviteStatus;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("InviteRestController — интеграционные тесты")
class InviteRestControllerIT {

  @Container
  static PostgreSQLContainer<?> postgres =
      new PostgreSQLContainer<>("postgres:16-alpine")
          .withDatabaseName("demo_test")
          .withUsername("demo")
          .withPassword("demo_secret");

  @DynamicPropertySource
  static void setProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", postgres::getJdbcUrl);
    registry.add("spring.datasource.username", postgres::getUsername);
    registry.add("spring.datasource.password", postgres::getPassword);
  }

  @Autowired private MockMvc mockMvc;

  @Autowired private InviteJpaRepository inviteRepository;

  @Autowired private CompanyJpaRepository companyRepository;

  @Autowired private PersonJpaRepository personRepository;

  @Autowired private LinkJpaRepository linkRepository;

  @BeforeEach
  void cleanUp() {
    linkRepository.deleteAll();
    inviteRepository.deleteAll();
    companyRepository.deleteAll();
    personRepository.deleteAll();
  }

  @Test
  void createInviteShouldReturnCreatedWhenSuccess() throws Exception {
    CompanyEntity company = createCompanyEntity("TestCorp", "000000000000");
    companyRepository.save(company);
    String json =
        """
        {
        "email": "test@test.ru",
        "companyId": "%s",
        "role": "CUSTOMER",
        "expiresInHours": "24"
        }
        """
            .formatted(company.getId());

    mockMvc
        .perform(post("/api/v1/invites").contentType(MediaType.APPLICATION_JSON).content(json))
        .andExpect(status().isCreated())
        .andExpect(header().string("location", matchesPattern("/api/v1/invites/.+")))
        .andExpect(jsonPath("$.id").exists())
        .andExpect(jsonPath("$.email").value("test@test.ru"))
        .andExpect(jsonPath("$.companyId").value(company.getId().toString()))
        .andExpect(jsonPath("$.companyName").value(company.getName()))
        .andExpect(jsonPath("$.role").value("CUSTOMER"))
        .andExpect(jsonPath("$.status").value("PENDING"))
        .andExpect(jsonPath("$.inviterPersonId").isEmpty())
        .andExpect(jsonPath("$.referralCode").exists())
        .andExpect(jsonPath("$.referralCode").value(matchesPattern("^[A-Za-z0-9]{8}$")))
        .andExpect(jsonPath("$.createdAt").exists())
        .andExpect(jsonPath("$.expiresAt").exists());
  }

  @ParameterizedTest
  @CsvSource({
    "testtest.ru, CUSTOMER, 24",
    ",               CUSTOMER, 24",
    "test@mail.com,  INVALID,  24",
    "test@mail.com,  CUSTOMER, 0",
    "test@mail.com,  CUSTOMER, 169"
  })
  void createInviteShouldReturnBadRequestWhenDataIsInvalid(String email, String role, int hours)
      throws Exception {
    UUID id = UUID.randomUUID();
    String json =
        """
        {
        "email": "%s",
        "companyId": "%s",
        "role": "%s",
        "expiresInHours": "%d"
        }
        """
            .formatted(email, id, role, hours);

    mockMvc
        .perform(post("/api/v1/invites").contentType(MediaType.APPLICATION_JSON).content(json))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
  }

  @Test
  void createInviteShouldReturnBadRequestWhenCompanyNotExists() throws Exception {
    UUID id = UUID.randomUUID();
    String json =
        """
        {
        "email": "test@test.ru",
        "companyId": "%s",
        "role": "CUSTOMER",
        "expiresInHours": 24
        }
        """
            .formatted(id);

    mockMvc
        .perform(post("/api/v1/invites").contentType(MediaType.APPLICATION_JSON).content(json))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
  }

  @Test
  void createInviteShouldReturnConflictWhenInviteAlreadyExists() throws Exception {
    CompanyEntity company = createCompanyEntity("TestCorp", "000000000000");
    UUID companyId = company.getId();
    companyRepository.save(company);
    InviteEntity invite = createInviteEntity("test@test.ru", companyId, "CUSTOMER");
    inviteRepository.save(invite);

    String json =
        """
        {
        "email": "test@test.ru",
        "companyId": "%s",
        "role": "CUSTOMER",
        "expiresInHours": 24
        }
        """
            .formatted(companyId);

    mockMvc
        .perform(post("/api/v1/invites").contentType(MediaType.APPLICATION_JSON).content(json))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("INVITE_CONFLICT"));
  }

  CompanyEntity createCompanyEntity(String name, String inn) {
    return new CompanyEntity(
        UUID.randomUUID(), name, inn, LocalDateTime.now(), LocalDateTime.now(), null);
  }

  InviteEntity createInviteEntity(String email, UUID companyId, String role) {
    InviteEntity invite = new InviteEntity();
    invite.setId(UUID.randomUUID());
    invite.setEmail(email);
    invite.setCompanyId(companyId);
    invite.setRole(role);
    invite.setStatus(InviteStatus.PENDING);
    invite.setReferralCode("11111111");
    invite.setInviterPersonId(UUID.randomUUID());
    invite.setCreatedAt(LocalDateTime.now());
    invite.setExpiresAt(invite.getCreatedAt().plusHours(24));
    return invite;
  }

  @Test
  void getInviteShouldReturnOkWhenSuccess() throws Exception {
    CompanyEntity company = createCompanyEntity("TestCorp", "000000000000");
    companyRepository.save(company);

    InviteEntity invite = createInviteEntity("test@test.ru", company.getId(), "CUSTOMER");
    inviteRepository.save(invite);

    mockMvc
        .perform(get("/api/v1/invites/" + invite.getReferralCode()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(invite.getId().toString()))
        .andExpect(jsonPath("$.email").value(invite.getEmail()))
        .andExpect(jsonPath("$.companyId").value(invite.getCompanyId().toString()))
        .andExpect(jsonPath("$.companyName").value(company.getName()))
        .andExpect(jsonPath("$.role").value(invite.getRole()))
        .andExpect(jsonPath("$.status").value(invite.getStatus().toString()))
        .andExpect(jsonPath("$.inviterPersonId").value(invite.getInviterPersonId().toString()))
        .andExpect(jsonPath("$.referralCode").value(invite.getReferralCode()))
        .andExpect(jsonPath("$.createdAt").exists())
        .andExpect(jsonPath("$.expiresAt").exists());
  }

  @Test
  void getInviteShouldReturnOkAndChangeStatusWhenInviteExpired() throws Exception {
    CompanyEntity company = createCompanyEntity("TestCorp", "000000000000");
    companyRepository.save(company);

    InviteEntity invite = createInviteEntity("test@test.ru", company.getId(), "CUSTOMER");
    invite.setExpiresAt(LocalDateTime.now().minusHours(24));
    inviteRepository.save(invite);

    mockMvc
        .perform(get("/api/v1/invites/" + invite.getReferralCode()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(invite.getId().toString()))
        .andExpect(jsonPath("$.email").value(invite.getEmail()))
        .andExpect(jsonPath("$.companyId").value(invite.getCompanyId().toString()))
        .andExpect(jsonPath("$.companyName").value(company.getName()))
        .andExpect(jsonPath("$.role").value(invite.getRole()))
        .andExpect(jsonPath("$.status").value(InviteStatus.EXPIRED.toString()))
        .andExpect(jsonPath("$.inviterPersonId").value(invite.getInviterPersonId().toString()))
        .andExpect(jsonPath("$.referralCode").value(invite.getReferralCode()))
        .andExpect(jsonPath("$.createdAt").exists())
        .andExpect(jsonPath("$.expiresAt").exists());
  }

  @Test
  void getInviteShouldReturnNotFoundWhenInviteNotExists() throws Exception {
    mockMvc
        .perform(get("/api/v1/invites/" + "11111111"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.errorCode").value("INVITE_NOT_FOUND"));
  }

  @Test
  void getInviteShouldReturnBadRequestWhenReferralCodeInvalid() throws Exception {
    mockMvc
        .perform(get("/api/v1/invites/" + "1"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
  }

  @Test
  void acceptInviteShouldReturnOkWhenNeedToCreateNewPerson() throws Exception {
    CompanyEntity company = createCompanyEntity("TestCorp", "111111111111");
    companyRepository.save(company);

    InviteEntity invite = createInviteEntity("test@test.ru", company.getId(), "CUSTOMER");
    inviteRepository.save(invite);

    String json =
        """
        {
            "fullName": "Ivan Ivanov",
            "email": "test@test.ru"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/invites/" + invite.getReferralCode() + "/accept")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.person.id").exists())
        .andExpect(jsonPath("$.person.fullName").value("Ivan Ivanov"))
        .andExpect(jsonPath("$.person.email").value(invite.getEmail()))
        .andExpect(jsonPath("$.person.phone").isEmpty())
        .andExpect(jsonPath("$.person.createdAt").exists())
        .andExpect(jsonPath("$.person.updatedAt").exists())

        // Проверяем company
        .andExpect(jsonPath("$.company.id").value(company.getId().toString()))
        .andExpect(jsonPath("$.company.name").value(company.getName()))
        .andExpect(jsonPath("$.company.persons").isArray())
        .andExpect(jsonPath("$.company.persons[0].fullName").value("Ivan Ivanov"))
        .andExpect(jsonPath("$.company.createdAt").exists())

        // Проверяем invite
        .andExpect(jsonPath("$.invite.id").exists())
        .andExpect(jsonPath("$.invite.email").value(invite.getEmail()))
        .andExpect(jsonPath("$.invite.companyId").value(company.getId().toString()))
        .andExpect(jsonPath("$.invite.companyName").value(company.getName()))
        .andExpect(jsonPath("$.invite.role").value(invite.getRole()))
        .andExpect(jsonPath("$.invite.status").value("ACCEPTED"))
        .andExpect(jsonPath("$.invite.referralCode").value(invite.getReferralCode()))
        .andExpect(jsonPath("$.invite.expiresAt").exists());
  }

  @Test
  void acceptInviteShouldReturnOkWhenNeedToLinkPerson() throws Exception {
    PersonEntity person = createPersonEntity("Ivan Ivanov", "test@test.ru", "");
    personRepository.save(person);

    CompanyEntity company = createCompanyEntity("TestCorp", "111111111111");
    companyRepository.save(company);

    InviteEntity invite = createInviteEntity("test@test.ru", company.getId(), "CUSTOMER");
    inviteRepository.save(invite);

    String json =
        """
        {
            "fullName": "Ivan Ivanov",
            "email": "test@test.ru"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/invites/" + invite.getReferralCode() + "/accept")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.person.id").value(person.getId().toString()))
        .andExpect(jsonPath("$.person.fullName").value(person.getFullName()))
        .andExpect(jsonPath("$.person.email").value(person.getEmail()))
        .andExpect(jsonPath("$.person.phone").value(person.getPhone()))
        .andExpect(jsonPath("$.person.createdAt").exists())
        .andExpect(jsonPath("$.person.updatedAt").exists())

        // Проверяем company
        .andExpect(jsonPath("$.company.id").value(company.getId().toString()))
        .andExpect(jsonPath("$.company.name").value(company.getName()))
        .andExpect(jsonPath("$.company.persons").isArray())
        .andExpect(jsonPath("$.company.persons[0].fullName").value(person.getFullName()))
        .andExpect(jsonPath("$.company.createdAt").exists())

        // Проверяем invite
        .andExpect(jsonPath("$.invite.id").exists())
        .andExpect(jsonPath("$.invite.email").value(invite.getEmail()))
        .andExpect(jsonPath("$.invite.companyId").value(company.getId().toString()))
        .andExpect(jsonPath("$.invite.companyName").value(company.getName()))
        .andExpect(jsonPath("$.invite.role").value(invite.getRole()))
        .andExpect(jsonPath("$.invite.status").value("ACCEPTED"))
        .andExpect(jsonPath("$.invite.referralCode").value(invite.getReferralCode()))
        .andExpect(jsonPath("$.invite.expiresAt").exists());
  }

  @ParameterizedTest
  @CsvSource({
    ", test@mail.com",
    "Ivan Ivanov , ",
    "Ivan Ivanov , testmail.com",
    "Ivan Ivanov , another@mail.com"
  })
  void acceptInviteShouldReturnBadRequestWhenDataIsInvalid(String fullName, String email)
      throws Exception {
    InviteEntity invite = createInviteEntity("test@mail.ru", UUID.randomUUID(), "CUSTOMER");
    invite.setStatus(InviteStatus.EXPIRED);
    inviteRepository.save(invite);

    String json =
        """
        {
            "fullName": "%s",
            "email": "%s"
        }
        """
            .formatted(fullName, email);

    mockMvc
        .perform(
            post("/api/v1/invites/" + invite.getReferralCode() + "/accept")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
  }

  @Test
  void acceptInviteShouldReturnNotFoundWhenReferralCodeNotExists() throws Exception {
    String json =
        """
        {
            "fullName": "Ivan Ivanov",
            "email": "test@mail.ru"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/invites/" + 12345678 + "/accept")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.errorCode").value("INVITE_NOT_FOUND"));
  }

  @Test
  void acceptInviteShouldReturnConflictWhenLinkAlreadyExists() throws Exception {
    PersonEntity person = createPersonEntity("Ivan Ivanov", "test@test.ru", "");
    personRepository.save(person);

    CompanyEntity company = createCompanyEntity("TestCorp", "111111111111");
    companyRepository.save(company);

    addLink(person.getId().toString(), company.getId().toString(), "CUSTOMER", "");

    InviteEntity invite = createInviteEntity(person.getEmail(), company.getId(), "CUSTOMER");
    inviteRepository.save(invite);

    String json =
        """
        {
            "fullName": "%s",
            "email": "%s"
        }
        """
            .formatted(person.getFullName(), person.getEmail());

    mockMvc
        .perform(
            post("/api/v1/invites/" + invite.getReferralCode() + "/accept")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("LINK_ALREADY_EXISTS"));
  }

  @Test
  void acceptInviteShouldReturnConflictWhenInviteAlreadyAccepted() throws Exception {
    InviteEntity invite = createInviteEntity("test@mail.ru", UUID.randomUUID(), "CUSTOMER");
    invite.setStatus(InviteStatus.ACCEPTED);
    inviteRepository.save(invite);

    String json =
        """
        {
            "fullName": "Ivan Ivanov",
            "email": "test@mail.ru"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/invites/" + invite.getReferralCode() + "/accept")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("INVITE_ALREADY_USED"));
  }

  @Test
  void acceptInviteShouldReturnGoneWhenInviteExpired() throws Exception {
    InviteEntity invite = createInviteEntity("test@mail.ru", UUID.randomUUID(), "CUSTOMER");
    invite.setStatus(InviteStatus.EXPIRED);
    inviteRepository.save(invite);

    String json =
        """
        {
            "fullName": "Ivan Ivanov",
            "email": "test@mail.ru"
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/invites/" + invite.getReferralCode() + "/accept")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
        .andExpect(status().isGone())
        .andExpect(jsonPath("$.errorCode").value("INVITE_EXPIRES"));
  }

  PersonEntity createPersonEntity(String fullName, String email, String phone) {
    return new PersonEntity(
        UUID.randomUUID(), fullName, email, phone, LocalDateTime.now(), null, null);
  }

  String addLink(String personId, String companyId, String role, String title) throws Exception {

    String json =
        """
        {
          "role": "%s",
          "title": "%s"
        }
        """
            .formatted(role, title);

    MvcResult linkResult =
        mockMvc
            .perform(
                post("/api/v1/persons/" + personId + "/companies/" + companyId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").isNotEmpty())
            .andExpect(jsonPath("$.personId").value(personId))
            .andExpect(jsonPath("$.companyId").value(companyId))
            .andReturn();

    String responseJson = linkResult.getResponse().getContentAsString();
    return JsonPath.parse(responseJson).read("$.id");
  }
}
