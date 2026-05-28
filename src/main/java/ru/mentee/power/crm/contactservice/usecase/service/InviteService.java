package ru.mentee.power.crm.contactservice.usecase.service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mentee.power.crm.contactservice.domain.exception.BusinessRuleViolationException;
import ru.mentee.power.crm.contactservice.domain.exception.EntityNotFoundException;
import ru.mentee.power.crm.contactservice.domain.exception.ExpiredException;
import ru.mentee.power.crm.contactservice.domain.exception.ValidationException;
import ru.mentee.power.crm.contactservice.domain.model.Invite;
import ru.mentee.power.crm.contactservice.domain.model.InviteStatus;
import ru.mentee.power.crm.contactservice.domain.model.Person;
import ru.mentee.power.crm.contactservice.domain.model.PersonRole;
import ru.mentee.power.crm.contactservice.usecase.port.input.InviteUseCase;
import ru.mentee.power.crm.contactservice.usecase.port.output.CompanyOutPort;
import ru.mentee.power.crm.contactservice.usecase.port.output.InviteOutPort;
import ru.mentee.power.crm.contactservice.usecase.port.output.PersonCompanyLinkOutPort;
import ru.mentee.power.crm.contactservice.usecase.port.output.PersonOutPort;
import ru.mentee.power.crm.contactservice.usecase.vo.PersonCompanyLinkValueObject;

@Service
@RequiredArgsConstructor
public class InviteService implements InviteUseCase {
  private final InviteOutPort inviteOutPort;
  private final CompanyOutPort companyOutPort;
  private final PersonOutPort personOutPort;
  private final PersonCompanyLinkOutPort linkOutPort;

  private static final String CHARACTERS =
      "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
  private static final SecureRandom RANDOM = new SecureRandom();

  @Transactional
  @Override
  public Invite create(Invite invite, long expiresInHours) {
    if (expiresInHours <= 0 || expiresInHours > 168) {
      throw new ValidationException("expiresInHours must be between" + 0 + "and" + 168);
    }
    if (!companyOutPort.existsById(invite.getCompanyId())) {
      throw new ValidationException("Existing company needed");
    }
    if (inviteOutPort.existsInviteWithStatus(
        invite.getEmail(), invite.getCompanyId(), InviteStatus.PENDING)) {
      throw BusinessRuleViolationException.inviteConflict(invite.getEmail(), invite.getCompanyId());
    }

    invite.setExpiresAt(invite.getCreatedAt().plusHours(expiresInHours));
    invite.setReferralCode(generateUniqueReferralCode());

    return inviteOutPort.createInvite(invite);
  }

  @Transactional
  @Override
  public Invite findByReferralCode(String code) {

    Invite invite =
        inviteOutPort
            .findByReferralCode(code)
            .orElseThrow(() -> EntityNotFoundException.forInvite(code));

    return updateExpiredStatus(invite);
  }

  @Transactional
  @Override
  public Invite acceptInvite(String code, String fullName, String email, String phone) {
    Invite invite =
        inviteOutPort
            .findByReferralCode(code)
            .orElseThrow(() -> EntityNotFoundException.forInvite(code));

    if (!invite.getEmail().equals(email)) {
      throw new ValidationException("Email " + email + " does not match invite email");
    }

    invite = updateExpiredStatus(invite);

    if (invite.getStatus().equals(InviteStatus.ACCEPTED)) {
      throw BusinessRuleViolationException.inviteUsed(code);
    }
    if (invite.getStatus().equals(InviteStatus.EXPIRED)) {
      throw ExpiredException.forInvite(code);
    }

    Optional<Person> person = personOutPort.findByEmail(invite.getEmail());

    if (person.isPresent()) {
      if (linkOutPort.existsByPersonIdAndCompanyId(person.get().getId(), invite.getCompanyId())) {
        throw BusinessRuleViolationException.linkConflict(
            person.get().getId(), invite.getCompanyId());
      }
      createLink(person.get().getId(), invite.getCompanyId(), invite.getRole());
    } else {
      UUID personId = personOutPort.save(createPerson(fullName, email, phone)).getId();
      createLink(personId, invite.getCompanyId(), invite.getRole());
    }

    invite.setStatus(InviteStatus.ACCEPTED);
    invite = inviteOutPort.updateInvite(invite);

    return invite;
  }

  private String generateUniqueReferralCode() {
    String code;
    do {
      code = generateReferralCode();
    } while (inviteOutPort.existsByReferralCode(code));
    return code;
  }

  private static String generateReferralCode() {
    StringBuilder sb = new StringBuilder(8);
    for (int i = 0; i < 8; i++) {
      sb.append(CHARACTERS.charAt(RANDOM.nextInt(CHARACTERS.length())));
    }
    return sb.toString();
  }

  private Invite updateExpiredStatus(Invite invite) {
    Invite updatedInvite = invite;

    if (updatedInvite.getStatus().equals(InviteStatus.PENDING)
        && updatedInvite.getExpiresAt().isBefore(LocalDateTime.now())) {
      updatedInvite.setStatus(InviteStatus.EXPIRED);
      updatedInvite = inviteOutPort.updateInvite(updatedInvite);
    }

    return updatedInvite;
  }

  private Person createPerson(String fullName, String email, String phone) {
    Person person = new Person();
    person.setFullName(fullName);
    person.setEmail(email);
    person.setPhone(phone);
    return person;
  }

  private PersonCompanyLinkValueObject createLink(UUID personId, UUID companyId, PersonRole role) {
    return linkOutPort.createLink(personId, companyId, role.toString(), null);
  }
}
