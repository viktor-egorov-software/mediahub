package ru.mediahub.podcast;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mediahub.error.NotFoundException;
import ru.mediahub.podcast.PodcastResponse.EpisodeResponse;

import java.util.List;

@Service
@Transactional(readOnly = true)
class PodcastService {
    private final PodcastRepository podcasts;

    PodcastService(PodcastRepository podcasts) {
        this.podcasts = podcasts;
    }

    @Transactional
    public PodcastResponse create(PodcastRequest request) {
        Podcast podcast = new Podcast(request.title(), episodeDetails(request));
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
        podcast.replace(request.title(), episodeDetails(request));
        return PodcastResponse.from(podcast);
    }

    @Transactional
    public void delete(long id) {
        podcasts.delete(find(id));
    }

    @Transactional
    public EpisodeResponse addEpisode(long id, EpisodeRequest request) {
        return EpisodeResponse.from(find(id).addEpisode(detailsOf(request)));
    }

    public List<EpisodeResponse> listEpisodes(long id) {
        return PodcastResponse.episodesFrom(find(id));
    }

    public EpisodeResponse getEpisode(long id, int number) {
        return EpisodeResponse.from(find(id).getEpisode(number));
    }

    @Transactional
    public EpisodeResponse replaceEpisode(long id, int number, EpisodeUpdateRequest request) {
        return EpisodeResponse.from(find(id).replaceEpisode(
                new Episode.Details(number, request.title(), request.audioUrl(), request.durationSeconds())));
    }

    @Transactional
    public void deleteEpisode(long id, int number) {
        find(id).deleteEpisode(number);
    }

    private static List<Episode.Details> episodeDetails(PodcastRequest request) {
        return request.episodes().stream().map(PodcastService::detailsOf).toList();
    }

    private static Episode.Details detailsOf(EpisodeRequest request) {
        return new Episode.Details(request.number(), request.title(), request.audioUrl(), request.durationSeconds());
    }

    private Podcast find(long id) {
        return podcasts.findById(id)
                .orElseThrow(() -> new NotFoundException("Подкаст с id " + id + " не найден"));
    }
}
