package ru.mentee.power.crm.demo.adapter.input.rest;

import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ru.mentee.power.crm.demo.domain.exception.DuplicateEmailException;
import ru.mentee.power.crm.demo.domain.exception.PersonNotFoundException;

/**
 * Централизованная обработка исключений — RFC 7807 ProblemDetail.
 *
 * <p>Каждый {@code @ExceptionHandler} переводит доменное или инфраструктурное исключение в
 * стандартный формат {@link ProblemDetail}. Клиент всегда получает одну и ту же структуру ответа
 * при ошибках.
 *
 * <p>URI-ы типов ошибок — стабильные идентификаторы, описанные в {@code error-standard.md}.
 */
@RestControllerAdvice
public class RestExceptionHandler {

  /** 404 — персона не найдена. */
  @ExceptionHandler(PersonNotFoundException.class)
  public ProblemDetail handlePersonNotFound(PersonNotFoundException ex) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    problem.setType(URI.create("/problems/not-found"));
    problem.setTitle("Персона не найдена");
    problem.setProperty("personId", ex.getPersonId().toString());
    return problem;
  }

  /** 409 — дублирующийся email. */
  @ExceptionHandler(DuplicateEmailException.class)
  public ProblemDetail handleDuplicateEmail(DuplicateEmailException ex) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    problem.setType(URI.create("/problems/conflict"));
    problem.setTitle("Конфликт: email уже занят");
    problem.setProperty("email", ex.getEmail());
    return problem;
  }

  /**
   * 400 — ошибка валидации Bean Validation.
   *
   * <p>Собирает все поля с нарушениями в одно сообщение, чтобы клиент видел все ошибки сразу, а не
   * по одной.
   */
  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
    StringBuilder detail = new StringBuilder("Ошибки валидации: ");
    for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
      detail
          .append("[")
          .append(fieldError.getField())
          .append(": ")
          .append(fieldError.getDefaultMessage())
          .append("] ");
    }
    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail.toString().trim());
    problem.setType(URI.create("/problems/validation"));
    problem.setTitle("Ошибка валидации входных данных");
    return problem;
  }
}
