package ru.mediahub.video;

import jakarta.validation.Valid;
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
import ru.mediahub.ranking.ViewRanking;

import java.net.URI;
import java.util.Set;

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

    @PostMapping
    ResponseEntity<VideoResponse> create(@Valid @RequestBody VideoRequest request) {
        VideoResponse video = videos.create(request);
        return ResponseEntity.created(URI.create("/api/videos/" + video.id())).body(video);
    }

    @GetMapping
    Page<VideoResponse> list(Pageable pageable) {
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

    @GetMapping("/{id}")
    VideoResponse get(@PathVariable("id") long id) {
        VideoResponse response = videos.get(id);
        ranking.recordView(new ContentRef(ContentType.VIDEOS, id));
        return response;
    }

    @PutMapping("/{id}")
    VideoResponse replace(@PathVariable("id") long id, @Valid @RequestBody VideoRequest request) {
        return videos.replace(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable("id") long id) {
        videos.delete(id);
    }
}
