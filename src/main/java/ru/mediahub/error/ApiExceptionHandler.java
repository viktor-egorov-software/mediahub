package ru.mediahub.error;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import ru.mediahub.podcast.DuplicateEpisodeNumberException;

import java.util.List;

@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {
    record FieldViolation(String field, String message) {
    }

    @ExceptionHandler(DuplicateEpisodeNumberException.class)
    ProblemDetail duplicateEpisodeNumber(DuplicateEpisodeNumberException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
        problem.setProperty("errors", List.of(new FieldViolation(exception.getField(), exception.getMessage())));
        return problem;
    }

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return handleExceptionInternal(ex, validationProblem(status, ex.getFieldErrors()), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        var fields = ex.getBeanResults().stream()
                .flatMap(result -> result.getFieldErrors().stream())
                .toList();
        if (fields.isEmpty()) {
            return super.handleHandlerMethodValidationException(ex, headers, status, request);
        }
        return handleExceptionInternal(ex, validationProblem(status, fields), headers, status, request);
    }

    private static ProblemDetail validationProblem(HttpStatusCode status, List<FieldError> fields) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "Проверьте поля запроса");
        problem.setProperty("errors", fields.stream()
                .map(error -> new FieldViolation(error.getField(), error.getDefaultMessage()))
                .toList());
        return problem;
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "Некорректный JSON запроса");
        if (ex.getCause() instanceof InvalidFormatException invalid && !invalid.getPath().isEmpty()) {
            String field = invalid.getPath().getLast().getFieldName();
            problem.setProperty("errors", List.of(new FieldViolation(field, "Неверный формат значения")));
        }
        return handleExceptionInternal(ex, problem, headers, status, request);
    }
}
