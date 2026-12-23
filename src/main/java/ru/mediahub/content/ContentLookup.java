package ru.mediahub.content;

import org.springframework.stereotype.Component;
import ru.mediahub.article.ArticleRepository;
import ru.mediahub.podcast.PodcastRepository;
import ru.mediahub.video.VideoRepository;

@Component
public class ContentLookup {
    private final ArticleRepository articles;
    private final VideoRepository videos;
    private final PodcastRepository podcasts;

    ContentLookup(ArticleRepository articles, VideoRepository videos, PodcastRepository podcasts) {
        this.articles = articles;
        this.videos = videos;
        this.podcasts = podcasts;
    }

    public boolean exists(ContentRef ref) {
        return switch (ref.type()) {
            case ARTICLES -> articles.existsById(ref.id());
            case VIDEOS -> videos.existsById(ref.id());
            case PODCASTS -> podcasts.existsById(ref.id());
        };
    }
}
