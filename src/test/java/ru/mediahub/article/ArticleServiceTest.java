package ru.mediahub.article;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import ru.mediahub.content.ContentDeleted;
import ru.mediahub.content.ContentRef;
import ru.mediahub.content.ContentType;
import ru.mediahub.error.NotFoundException;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ArticleServiceTest {
    @Mock
    ArticleRepository repository;
    @Mock
    ApplicationEventPublisher events;
    @InjectMocks
    ArticleService service;

    private final ArticleRequest request = new ArticleRequest("Заголовок", "Текст", "Автор", LocalDate.of(2026, 3, 1));
    private final ArticleResponse response = new ArticleResponse(7, "Заголовок", "Текст", "Автор", request.publicationDate());

    private Article stored(Article article) {
        ReflectionTestUtils.setField(article, "id", 7L);
        return article;
    }

    @Test
    void returnsSavedArticle() {
        when(repository.save(any(Article.class))).thenAnswer(call -> stored(call.getArgument(0)));

        assertThat(service.create(request)).isEqualTo(response);
    }

    @Test
    void readsAndDeletesExistingArticle() {
        Article article = stored(new Article("Заголовок", "Текст", "Автор", request.publicationDate()));
        when(repository.findById(7L)).thenReturn(Optional.of(article));

        assertThat(service.get(7)).isEqualTo(response);
        service.delete(7);
        verify(repository).delete(article);
        verify(events).publishEvent(new ContentDeleted(new ContentRef(ContentType.ARTICLES, 7)));
    }

    @Test
    void replacesAllFieldsOfExistingArticle() {
        Article article = stored(new Article("A", "B", "C", LocalDate.of(2024, 1, 1)));
        when(repository.findById(7L)).thenReturn(Optional.of(article));
        when(repository.save(article)).thenReturn(article);

        assertThat(service.replace(7, request)).isEqualTo(response);
        assertThat(ArticleResponse.from(article)).isEqualTo(response);
        verify(repository).save(article);
    }

    @Test
    void rejectsOperationsOnMissingArticle() {
        assertThatThrownBy(() -> service.get(7)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.replace(7, request)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.delete(7)).isInstanceOf(NotFoundException.class);
    }
}
