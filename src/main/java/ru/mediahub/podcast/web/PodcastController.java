package ru.mediahub.podcast.web;

import jakarta.validation.Valid;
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
import ru.mediahub.ranking.ViewRanking;
import ru.mediahub.podcast.PodcastService;
import ru.mediahub.podcast.dto.PodcastRequest;
import ru.mediahub.podcast.dto.PodcastResponse;
import ru.mediahub.podcast.dto.PodcastSummary;

import java.net.URI;
import java.util.Set;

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

    @PostMapping
    ResponseEntity<PodcastResponse> create(@Valid @RequestBody PodcastRequest request) {
        PodcastResponse podcast = podcasts.create(request);
        return ResponseEntity.created(URI.create("/api/podcasts/" + podcast.id())).body(podcast);
    }

    @GetMapping
    Page<PodcastSummary> list(@SortDefault(sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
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

    @GetMapping("/{id}")
    PodcastResponse get(@PathVariable("id") long id) {
        PodcastResponse response = podcasts.get(id);
        ranking.recordView(new ContentRef(ContentType.PODCASTS, id));
        return response;
    }

    @PutMapping("/{id}")
    PodcastResponse replace(@PathVariable("id") long id, @Valid @RequestBody PodcastRequest request) {
        return podcasts.replace(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable("id") long id) {
        podcasts.delete(id);
    }
}
