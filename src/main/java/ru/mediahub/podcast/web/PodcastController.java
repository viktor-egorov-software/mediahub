package ru.mediahub.podcast.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.SortDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.mediahub.content.ContentRef;
import ru.mediahub.content.ContentType;
import ru.mediahub.error.ApiProblem;
import ru.mediahub.podcast.PodcastService;
import ru.mediahub.podcast.dto.PodcastRequest;
import ru.mediahub.podcast.dto.PodcastResponse;
import ru.mediahub.podcast.dto.PodcastSummary;
import ru.mediahub.ranking.ViewRanking;

import java.net.URI;
import java.util.Set;

@Tag(name = "Подкасты")
@ApiProblem.BadRequest
@RestController
@RequestMapping("/api/podcasts")
class PodcastController {
    private static final Set<String> SORT_FIELDS = Set.of("id", "title");
    private final PodcastService podcasts;
    private final ViewRanking ranking;

    PodcastController(PodcastService podcasts, ViewRanking ranking) {
        this.ranking = ranking;
        this.podcasts = podcasts;
    }

    @Operation(summary = "Создать подкаст")
    @ApiResponse(responseCode = "201", description = "Ресурс создан", useReturnTypeSchema = true,
            headers = @Header(name = "Location", description = "Путь к созданному ресурсу", schema = @Schema(type = "string")))
    @PostMapping
    ResponseEntity<PodcastResponse> create(@Valid @RequestBody PodcastRequest request) {
        PodcastResponse podcast = podcasts.create(request);
        return ResponseEntity.created(URI.create("/api/podcasts/" + podcast.id())).body(podcast);
    }

    @Operation(summary = "Страница подкастов",
            description = "Сортировка по id или title. По умолчанию по убыванию id.")
    @ApiResponse(responseCode = "200", description = "Успешный ответ", useReturnTypeSchema = true)
    @GetMapping
    Page<PodcastSummary> list(@SortDefault(sort = "id", direction = Sort.Direction.DESC) @ParameterObject Pageable pageable) {
        Sort sort = pageable.getSort();
        for (Sort.Order order : sort) {
            if (!SORT_FIELDS.contains(order.getProperty())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Сортировка доступна по id и title");
            }
        }
        if (sort.getOrderFor("id") == null) {
            sort = sort.and(Sort.by(Sort.Order.desc("id")));
        }
        return podcasts.list(PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort));
    }

    @Operation(summary = "Получить подкаст")
    @ApiProblem.NotFound
    @ApiResponse(responseCode = "200", description = "Успешный ответ", useReturnTypeSchema = true)
    @GetMapping("/{id}")
    PodcastResponse get(@PathVariable("id") long id) {
        PodcastResponse response = podcasts.get(id);
        ranking.recordView(new ContentRef(ContentType.PODCASTS, id));
        return response;
    }

    @Operation(summary = "Заменить подкаст",
            description = "Список episodes заменяется целиком. Пропущенные эпизоды удаляются, пустой массив удаляет все эпизоды.")
    @ApiProblem.NotFound
    @ApiResponse(responseCode = "200", description = "Успешный ответ", useReturnTypeSchema = true)
    @PutMapping("/{id}")
    PodcastResponse replace(@PathVariable("id") long id, @Valid @RequestBody PodcastRequest request) {
        return podcasts.replace(id, request);
    }

    @Operation(summary = "Удалить подкаст")
    @ApiProblem.NotFound
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable("id") long id) {
        podcasts.delete(id);
    }
}
