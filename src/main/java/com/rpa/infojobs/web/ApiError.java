package com.rpa.infojobs.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Corpo padrão de erro da API.
 *
 * @param code     código estável para o frontend/clientes (ex.: USER_ALREADY_EXISTS)
 * @param traceId  id de correlação — use-o ao investigar um incidente
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String code,
        String message,
        String path,
        String traceId,
        Map<String, List<String>> fieldErrors
) {

    public static ApiError of(HttpStatus status, String code, String message, HttpServletRequest request) {
        return of(status, code, message, request.getRequestURI(), null);
    }

    public static ApiError of(HttpStatus status, String code, String message, HttpServletRequest request,
                              Map<String, List<String>> fieldErrors) {
        return of(status, code, message, request.getRequestURI(), fieldErrors);
    }

    public static ApiError of(HttpStatus status, String code, String message, String path,
                              Map<String, List<String>> fieldErrors) {
        return new ApiError(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                code,
                message,
                path,
                MDC.get("traceId"),
                fieldErrors
        );
    }
}
