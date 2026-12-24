package ru.mediahub.article;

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
@CacheConfig(cacheNames = "articles")
@Transactional(readOnly = true)
class ArticleService {
    private final ArticleRepository articles;
    private final ApplicationEventPublisher events;

    ArticleService(ArticleRepository articles, ApplicationEventPublisher events) {
        this.articles = articles;
        this.events = events;
    }

    @Transactional
    public ArticleResponse create(ArticleRequest request) {
        Article article = new Article(request.title(), request.text(), request.author(), request.publicationDate());
        return ArticleResponse.from(articles.save(article));
    }

    public Page<ArticleSummary> list(Pageable pageable) {
        return articles.findAllBy(pageable);
    }

    @Cacheable
    public ArticleResponse get(long id) {
        return ArticleResponse.from(find(id));
    }

    @Transactional
    @CacheEvict(key = "#id")
    public ArticleResponse replace(long id, ArticleRequest request) {
        Article article = find(id);
        article.replace(request.title(), request.text(), request.author(), request.publicationDate());
        return ArticleResponse.from(articles.save(article));
    }

    @Transactional
    @CacheEvict
    public void delete(long id) {
        articles.delete(find(id));
        events.publishEvent(new ContentDeleted(new ContentRef(ContentType.ARTICLES, id)));
    }

    private Article find(long id) {
        return articles.findById(id)
                .orElseThrow(() -> new NotFoundException("Статья с id " + id + " не найдена"));
    }
}
