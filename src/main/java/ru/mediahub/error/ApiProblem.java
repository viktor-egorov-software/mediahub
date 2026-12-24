package ru.mediahub.error;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.net.URI;
import java.util.List;

@Schema(name = "ProblemDetail", description = "Ошибка по RFC 9457. При ошибках полей добавляется список errors.")
public record ApiProblem(URI type, String title, int status, String detail, @Schema(format = "uri-reference") URI instance,
                         List<ApiExceptionHandler.FieldViolation> errors) {
    @Retention(RetentionPolicy.RUNTIME)
    @ApiResponse(responseCode = "400", description = "Некорректный запрос",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class)))
    public @interface BadRequest {}

    @Retention(RetentionPolicy.RUNTIME)
    @ApiResponse(responseCode = "404", description = "Ресурс не найден",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class)))
    public @interface NotFound {}
}
