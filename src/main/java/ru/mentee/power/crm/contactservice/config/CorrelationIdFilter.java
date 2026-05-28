package ru.mentee.power.crm.contactservice.config;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Фильтр корреляционного идентификатора запроса.
 *
 * <p>Читает заголовок {@code X-Correlation-Id} из входящего запроса. Если заголовка нет —
 * генерирует новый UUID. Помещает значение в:
 *
 * <ul>
 *   <li>MDC (Mapped Diagnostic Context) — появляется в каждой строке лога как поле {@code
 *       correlationId}
 *   <li>Заголовок ответа {@code X-Correlation-Id} — клиент может связать запрос с логами
 * </ul>
 *
 * <p>Паттерн описан в {@code _shared/observability.md} курса MCRM.
 */
@Component
public class CorrelationIdFilter extends OncePerRequestFilter {

  /** Стандартное имя заголовка корреляции в MCRM. */
  public static final String CORRELATION_ID_HEADER = "X-Correlation-Id";

  /** Ключ MDC, используемый в logback.xml / logstash-encoder. */
  public static final String MDC_KEY = "correlationId";

  /**
   * Допустимый формат correlation-id: буквы, цифры, дефис, подчёркивание, до 64 символов.
   *
   * <p>Значение из входящего запроса пишется в заголовок ответа — поэтому его нужно валидировать.
   * Без проверки символы CR/LF во входных данных позволяют HTTP response splitting (CWE-113).
   * Сгенерированный UUID этому формату соответствует.
   */
  private static final Pattern SAFE_CORRELATION_ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");

  @SuppressFBWarnings(
      value = "HRS_REQUEST_PARAMETER_TO_HTTP_HEADER",
      justification =
          "correlationId валидируется паттерном SAFE_CORRELATION_ID — CR/LF в значении "
              + "невозможны, поэтому HTTP response splitting исключён")
  @Override
  protected void doFilterInternal(
      @NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull FilterChain filterChain)
      throws ServletException, IOException {

    String correlationId = request.getHeader(CORRELATION_ID_HEADER);
    // Значение клиента используем, только если оно безопасно; иначе генерируем своё.
    if (correlationId == null || !SAFE_CORRELATION_ID.matcher(correlationId).matches()) {
      correlationId = UUID.randomUUID().toString();
    }

    MDC.put(MDC_KEY, correlationId);
    response.setHeader(CORRELATION_ID_HEADER, correlationId);

    try {
      filterChain.doFilter(request, response);
    } finally {
      // Обязательная очистка MDC: без неё в пуле потоков correlationId «утечёт» в следующий запрос
      MDC.remove(MDC_KEY);
    }
  }
}
