package ru.mentee.power.crm.contactservice.usecase.port.input;

import ru.mentee.power.crm.contactservice.domain.model.Invite;

public interface InviteUseCase {
  Invite create(Invite invite, long expiresInHours);

  Invite findByReferralCode(String code);

  Invite acceptInvite(String code, String fullName, String email, String phone);
}
