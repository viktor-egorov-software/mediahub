package ru.mediahub.podcast.web;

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
import ru.mediahub.podcast.PodcastService;
import ru.mediahub.podcast.dto.EpisodeRequest;
import ru.mediahub.podcast.dto.EpisodeUpdateRequest;
import ru.mediahub.podcast.dto.PodcastResponse.EpisodeResponse;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/podcasts/{id}/episodes")
class EpisodeController {
    private final PodcastService podcasts;

    EpisodeController(PodcastService podcasts) {
        this.podcasts = podcasts;
    }

    @PostMapping
    ResponseEntity<EpisodeResponse> create(@PathVariable("id") long id, @Valid @RequestBody EpisodeRequest request) {
        var episode = podcasts.addEpisode(id, request);
        var location = URI.create("/api/podcasts/" + id + "/episodes/" + episode.number());
        return ResponseEntity.created(location).body(episode);
    }

    @GetMapping
    List<EpisodeResponse> list(@PathVariable("id") long id) {
        return podcasts.listEpisodes(id);
    }

    @GetMapping("/{number}")
    EpisodeResponse get(@PathVariable("id") long id, @PathVariable("number") @Positive int number) {
        return podcasts.getEpisode(id, number);
    }

    @PutMapping("/{number}")
    EpisodeResponse replace(@PathVariable("id") long id, @PathVariable("number") @Positive int number,
                            @Valid @RequestBody EpisodeUpdateRequest request) {
        return podcasts.replaceEpisode(id, number, request);
    }

    @DeleteMapping("/{number}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable("id") long id, @PathVariable("number") @Positive int number) {
        podcasts.deleteEpisode(id, number);
    }
}
