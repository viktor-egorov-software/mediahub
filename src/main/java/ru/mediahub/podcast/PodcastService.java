package ru.mediahub.podcast;

import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mediahub.content.ContentDeleted;
import ru.mediahub.content.ContentRef;
import ru.mediahub.content.ContentType;
import ru.mediahub.error.NotFoundException;
import ru.mediahub.podcast.dto.EpisodeRequest;
import ru.mediahub.podcast.dto.EpisodeUpdateRequest;
import ru.mediahub.podcast.dto.PodcastRequest;
import ru.mediahub.podcast.dto.PodcastResponse.EpisodeResponse;
import ru.mediahub.podcast.dto.PodcastResponse;
import ru.mediahub.podcast.dto.PodcastSummary;

import java.util.Comparator;
import java.util.List;

@Service
@CacheConfig(cacheNames = "podcasts")
@Transactional(readOnly = true)
public class PodcastService {
    private final PodcastRepository podcasts;
    private final ApplicationEventPublisher events;

    PodcastService(PodcastRepository podcasts, ApplicationEventPublisher events) {
        this.podcasts = podcasts;
        this.events = events;
    }

    @Transactional
    public PodcastResponse create(PodcastRequest request) {
        Podcast podcast = new Podcast(request.title(), episodeDetails(request));
        return podcastResponse(podcasts.save(podcast));
    }

    public Page<PodcastSummary> list(Pageable pageable) {
        return podcasts.findAllBy(pageable);
    }

    @Cacheable
    public PodcastResponse get(long id) {
        return podcastResponse(find(id));
    }

    @Transactional
    @CacheEvict(key = "#id")
    public PodcastResponse replace(long id, PodcastRequest request) {
        Podcast podcast = find(id);
        podcast.replace(request.title(), episodeDetails(request));
        return podcastResponse(podcast);
    }

    @Transactional
    @CacheEvict
    public void delete(long id) {
        podcasts.delete(find(id));
        events.publishEvent(new ContentDeleted(new ContentRef(ContentType.PODCASTS, id)));
    }

    @Transactional
    @CacheEvict(key = "#id")
    public EpisodeResponse addEpisode(long id, EpisodeRequest request) {
        return episodeResponse(find(id).addEpisode(detailsOf(request)));
    }

    public List<EpisodeResponse> listEpisodes(long id) {
        return episodesFrom(find(id));
    }

    public EpisodeResponse getEpisode(long id, int number) {
        return episodeResponse(find(id).getEpisode(number));
    }

    @Transactional
    @CacheEvict(key = "#id")
    public EpisodeResponse replaceEpisode(long id, int number, EpisodeUpdateRequest request) {
        return episodeResponse(find(id).replaceEpisode(
                new Episode.Details(number, request.title(), request.audioUrl(), request.durationSeconds())));
    }

    @Transactional
    @CacheEvict(key = "#id")
    public void deleteEpisode(long id, int number) {
        find(id).deleteEpisode(number);
    }

    private static EpisodeResponse episodeResponse(Episode episode) {
        return new EpisodeResponse(episode.getNumber(), episode.getTitle(), episode.getAudioUrl(), episode.getDurationSeconds());
    }

    private static PodcastResponse podcastResponse(Podcast podcast) {
        return new PodcastResponse(podcast.getId(), podcast.getTitle(), episodesFrom(podcast));
    }

    private static List<EpisodeResponse> episodesFrom(Podcast podcast) {
        return podcast.getEpisodes().stream()
                .sorted(Comparator.comparingInt(Episode::getNumber))
                .map(PodcastService::episodeResponse)
                .toList();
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
