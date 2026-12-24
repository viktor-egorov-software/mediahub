package ru.mediahub.video;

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
import ru.mediahub.ranking.ViewRanking;

import java.net.URI;
import java.util.Set;

@Tag(name = "Видео")
@ApiProblem.BadRequest
@RestController
@RequestMapping("/api/videos")
class VideoController {
    private static final Set<String> SORT_FIELDS = Set.of("id", "title", "url", "durationSeconds");
    private final VideoService videos;
    private final ViewRanking ranking;

    VideoController(VideoService videos, ViewRanking ranking) {
        this.ranking = ranking;
        this.videos = videos;
    }

    @Operation(summary = "Создать видео")
    @ApiResponse(responseCode = "201", description = "Ресурс создан", useReturnTypeSchema = true,
            headers = @Header(name = "Location", description = "Путь к созданному ресурсу", schema = @Schema(type = "string")))
    @PostMapping
    ResponseEntity<VideoResponse> create(@Valid @RequestBody VideoRequest request) {
        VideoResponse video = videos.create(request);
        return ResponseEntity.created(URI.create("/api/videos/" + video.id())).body(video);
    }

    @Operation(summary = "Страница видео",
            description = "Сортировка по id, title, url или durationSeconds. По умолчанию по убыванию id.")
    @ApiResponse(responseCode = "200", description = "Успешный ответ", useReturnTypeSchema = true)
    @GetMapping
    Page<VideoResponse> list(@ParameterObject Pageable pageable) {
        Sort sort = pageable.getSort();
        for (Sort.Order order : sort) {
            if (!SORT_FIELDS.contains(order.getProperty())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Сортировка доступна по id, title, url и durationSeconds");
            }
        }
        if (sort.getOrderFor("id") == null) {
            sort = sort.and(Sort.by(Sort.Order.desc("id")));
        }
        return videos.list(PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort));
    }

    @Operation(summary = "Получить видео")
    @ApiProblem.NotFound
    @ApiResponse(responseCode = "200", description = "Успешный ответ", useReturnTypeSchema = true)
    @GetMapping("/{id}")
    VideoResponse get(@PathVariable("id") long id) {
        VideoResponse response = videos.get(id);
        ranking.recordView(new ContentRef(ContentType.VIDEOS, id));
        return response;
    }

    @Operation(summary = "Заменить видео")
    @ApiProblem.NotFound
    @ApiResponse(responseCode = "200", description = "Успешный ответ", useReturnTypeSchema = true)
    @PutMapping("/{id}")
    VideoResponse replace(@PathVariable("id") long id, @Valid @RequestBody VideoRequest request) {
        return videos.replace(id, request);
    }

    @Operation(summary = "Удалить видео")
    @ApiProblem.NotFound
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable("id") long id) {
        videos.delete(id);
    }
}
