package ru.mediahub.podcast.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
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
import ru.mediahub.error.ApiProblem;
import ru.mediahub.podcast.PodcastService;
import ru.mediahub.podcast.dto.EpisodeRequest;
import ru.mediahub.podcast.dto.EpisodeUpdateRequest;
import ru.mediahub.podcast.dto.PodcastResponse.EpisodeResponse;

import java.net.URI;
import java.util.List;

@Tag(name = "Эпизоды")
@ApiProblem.BadRequest
@ApiProblem.NotFound
@RestController
@RequestMapping("/api/podcasts/{id}/episodes")
class EpisodeController {
    private final PodcastService podcasts;

    EpisodeController(PodcastService podcasts) {
        this.podcasts = podcasts;
    }

    @Operation(summary = "Создать эпизод",
            description = "Номер эпизода должен быть уникальным в пределах подкаста.")
    @ApiResponse(responseCode = "201", description = "Ресурс создан", useReturnTypeSchema = true,
            headers = @Header(name = "Location", description = "Путь к созданному ресурсу", schema = @Schema(type = "string")))
    @PostMapping
    ResponseEntity<EpisodeResponse> create(@PathVariable("id") long id, @Valid @RequestBody EpisodeRequest request) {
        var episode = podcasts.addEpisode(id, request);
        var location = URI.create("/api/podcasts/" + id + "/episodes/" + episode.number());
        return ResponseEntity.created(location).body(episode);
    }

    @Operation(summary = "Список эпизодов по возрастанию номера")
    @ApiResponse(responseCode = "200", description = "Успешный ответ", useReturnTypeSchema = true)
    @GetMapping
    List<EpisodeResponse> list(@PathVariable("id") long id) {
        return podcasts.listEpisodes(id);
    }

    @Operation(summary = "Получить эпизод")
    @ApiResponse(responseCode = "200", description = "Успешный ответ", useReturnTypeSchema = true)
    @GetMapping("/{number}")
    EpisodeResponse get(@PathVariable("id") long id, @PathVariable("number") @Positive int number) {
        return podcasts.getEpisode(id, number);
    }

    @Operation(summary = "Заменить эпизод")
    @ApiResponse(responseCode = "200", description = "Успешный ответ", useReturnTypeSchema = true)
    @PutMapping("/{number}")
    EpisodeResponse replace(@PathVariable("id") long id, @PathVariable("number") @Positive int number,
                            @Valid @RequestBody EpisodeUpdateRequest request) {
        return podcasts.replaceEpisode(id, number, request);
    }

    @Operation(summary = "Удалить эпизод")
    @DeleteMapping("/{number}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable("id") long id, @PathVariable("number") @Positive int number) {
        podcasts.deleteEpisode(id, number);
    }
}
