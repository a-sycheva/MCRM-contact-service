package ru.mentee.power.crm.demo.adapter.input.rest.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * DTO входящего запроса на создание персоны.
 *
 * <p>Аннотации валидации живут здесь, в адаптере — домен о них ничего не знает. При нарушении
 * constraints Spring выбрасывает {@code MethodArgumentNotValidException}, которое {@code
 * RestExceptionHandler} транслирует в {@code 400 Bad Request}.
 */
public record CreatePersonRequest(
    @NotBlank(message = "Имя не может быть пустым")
        @Size(max = 255, message = "Имя не может превышать 255 символов")
        String fullName,
    @NotBlank(message = "Email не может быть пустым") @Email(message = "Некорректный формат email")
        String email,
    @Size(max = 50, message = "Номер телефона не может превышать 50 символов") String phone) {}
