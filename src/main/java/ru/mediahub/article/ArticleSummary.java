package ru.mediahub.article;

import java.time.LocalDate;

public record ArticleSummary(long id, String title, String author, LocalDate publicationDate) {
}
