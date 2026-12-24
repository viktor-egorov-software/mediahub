package ru.mediahub.video;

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

@Service
@CacheConfig(cacheNames = "videos")
@Transactional(readOnly = true)
class VideoService {
    private final VideoRepository videos;
    private final ApplicationEventPublisher events;

    VideoService(VideoRepository videos, ApplicationEventPublisher events) {
        this.videos = videos;
        this.events = events;
    }

    @Transactional
    public VideoResponse create(VideoRequest request) {
        Video video = new Video(request.title(), request.url(), request.durationSeconds());
        return VideoResponse.from(videos.save(video));
    }

    public Page<VideoResponse> list(Pageable pageable) {
        return videos.findAll(pageable).map(VideoResponse::from);
    }

    @Cacheable
    public VideoResponse get(long id) {
        return VideoResponse.from(find(id));
    }

    @Transactional
    @CacheEvict(key = "#id")
    public VideoResponse replace(long id, VideoRequest request) {
        Video video = find(id);
        video.replace(request.title(), request.url(), request.durationSeconds());
        return VideoResponse.from(videos.save(video));
    }

    @Transactional
    @CacheEvict
    public void delete(long id) {
        videos.delete(find(id));
        events.publishEvent(new ContentDeleted(new ContentRef(ContentType.VIDEOS, id)));
    }

    private Video find(long id) {
        return videos.findById(id)
                .orElseThrow(() -> new NotFoundException("Видео с id " + id + " не найдено"));
    }
}
