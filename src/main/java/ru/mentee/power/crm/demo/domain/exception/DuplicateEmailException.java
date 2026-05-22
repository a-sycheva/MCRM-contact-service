package ru.mentee.power.crm.demo.domain.exception;

/**
 * Выбрасывается use case, когда в системе уже есть персона с таким email.
 *
 * <p>Доменное исключение — без Spring/HTTP. REST-адаптер транслирует в {@code 409 Conflict}.
 */
public class DuplicateEmailException extends RuntimeException {

  private final String email;

  public DuplicateEmailException(String email) {
    super("Персона с таким email уже существует: " + email);
    this.email = email;
  }

  public String getEmail() {
    return email;
  }
}
