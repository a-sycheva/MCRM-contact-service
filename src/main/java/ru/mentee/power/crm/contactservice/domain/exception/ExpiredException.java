package ru.mentee.power.crm.contactservice.domain.exception;

import lombok.Getter;

@Getter
public class ExpiredException extends RuntimeException {
  private final String errorCode;

  private ExpiredException(String message, String errorCode) {
    super(message);
    this.errorCode = errorCode;
  }

  public static ExpiredException forInvite(String referralCode) {
    return new ExpiredException(
        "Invite with referral code " + referralCode + " expires", "INVITE_EXPIRES");
  }
}
