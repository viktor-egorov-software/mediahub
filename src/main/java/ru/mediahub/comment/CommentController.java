package ru.mediahub.comment;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.mediahub.content.ContentRef;
import ru.mediahub.content.ContentType;
import ru.mediahub.error.ApiProblem;

import java.util.Locale;

@Tag(name = "Обсуждения")
@ApiProblem.BadRequest
@ApiProblem.NotFound
@RestController
@RequestMapping("/api/{type:articles|videos|podcasts}/{id}/comments")
class CommentController {
    private final CommentService comments;

    CommentController(CommentService comments) {
        this.comments = comments;
    }

    @Operation(summary = "Добавить комментарий")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CommentResponse create(@Parameter(schema = @Schema(allowableValues = {"articles", "videos", "podcasts"}))
                           @PathVariable String type, @PathVariable long id,
                           @Valid @RequestBody CommentRequest request) {
        return comments.create(content(type, id), null, request);
    }

    @Operation(summary = "Ответить на комментарий")
    @PostMapping("/{commentId}/replies")
    @ResponseStatus(HttpStatus.CREATED)
    CommentResponse reply(@Parameter(schema = @Schema(allowableValues = {"articles", "videos", "podcasts"}))
                          @PathVariable String type, @PathVariable long id, @PathVariable String commentId,
                          @Valid @RequestBody CommentRequest request) {
        return comments.create(content(type, id), commentId, request);
    }

    @Operation(summary = "Страница корневых комментариев со всеми ответами",
            description = "На каждом уровне порядок по возрастанию createdAt, затем id.")
    @ApiResponse(responseCode = "200", description = "Успешный ответ", useReturnTypeSchema = true)
    @GetMapping
    Page<CommentResponse> tree(@Parameter(schema = @Schema(allowableValues = {"articles", "videos", "podcasts"}))
                               @PathVariable String type, @PathVariable long id, @ParameterObject Pageable pageable) {
        Sort sort = pageable.getSort();
        if (sort.isSorted() && !sort.equals(Sort.by("createdAt")) && !sort.equals(Sort.by("createdAt", "id"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Комментарии упорядочены по возрастанию createdAt и id");
        }
        return comments.tree(content(type, id), pageable);
    }

    private static ContentRef content(String type, long id) {
        return new ContentRef(ContentType.valueOf(type.toUpperCase(Locale.ROOT)), id);
    }
}
