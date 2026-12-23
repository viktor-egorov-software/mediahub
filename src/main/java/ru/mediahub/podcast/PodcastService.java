package ru.mediahub.podcast;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mediahub.error.NotFoundException;

@Service
@Transactional(readOnly = true)
class PodcastService {
    private final PodcastRepository podcasts;

    PodcastService(PodcastRepository podcasts) {
        this.podcasts = podcasts;
    }

    @Transactional
    public PodcastResponse create(PodcastRequest request) {
        Podcast podcast = new Podcast(request.title(), request.episodes());
        return PodcastResponse.from(podcasts.save(podcast));
    }

    public Page<PodcastSummary> list(Pageable pageable) {
        return podcasts.findAllBy(pageable);
    }

    public PodcastResponse get(long id) {
        return PodcastResponse.from(find(id));
    }

    @Transactional
    public PodcastResponse replace(long id, PodcastRequest request) {
        Podcast podcast = find(id);
        podcast.replace(request.title(), request.episodes());
        return PodcastResponse.from(podcast);
    }

    @Transactional
    public void delete(long id) {
        podcasts.delete(find(id));
    }

    private Podcast find(long id) {
        return podcasts.findById(id)
                .orElseThrow(() -> new NotFoundException("Подкаст с id " + id + " не найден"));
    }
}
