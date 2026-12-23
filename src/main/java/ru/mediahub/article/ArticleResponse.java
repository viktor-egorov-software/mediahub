package ru.mediahub.article;

import java.time.LocalDate;

public record ArticleResponse(long id, String title, String text, String author, LocalDate publicationDate) {
    static ArticleResponse from(Article article) {
        return new ArticleResponse(article.getId(), article.getTitle(), article.getText(),
                article.getAuthor(), article.getPublicationDate());
    }
}
