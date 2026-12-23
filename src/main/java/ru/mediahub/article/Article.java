package ru.mediahub.article;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;

@Entity
@Table(name = "articles")
class Article {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String title;
    private String text;
    private String author;
    private LocalDate publicationDate;

    protected Article() {
    }

    Article(String title, String text, String author, LocalDate publicationDate) {
        replace(title, text, author, publicationDate);
    }

    void replace(String title, String text, String author, LocalDate publicationDate) {
        this.title = title;
        this.text = text;
        this.author = author;
        this.publicationDate = publicationDate;
    }

    Long getId() {
        return id;
    }

    String getTitle() {
        return title;
    }

    String getText() {
        return text;
    }

    String getAuthor() {
        return author;
    }

    LocalDate getPublicationDate() {
        return publicationDate;
    }
}
