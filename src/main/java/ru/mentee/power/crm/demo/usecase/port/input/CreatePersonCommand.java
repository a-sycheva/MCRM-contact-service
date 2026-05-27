package ru.mentee.power.crm.demo.usecase.port.input;

/**
 * Команда создания персоны — входные данные для {@link PersonUseCase#create}.
 *
 * <p>Record гарантирует иммутабельность. Не несёт аннотаций валидации — это ответственность
 * REST-адаптера (DTO-уровень).
 */
public record CreatePersonCommand(String fullName, String email, String phone) {}
